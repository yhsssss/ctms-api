package com.ctms.domain.user.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.portal.PortalUnavailableException;
import com.ctms.infrastructure.portal.PortalUserProvider;
import com.ctms.infrastructure.portal.PortalUserProvider.LoginResult;
import com.ctms.infrastructure.portal.PortalUserProvider.LoginStatus;
import com.ctms.infrastructure.portal.PortalUserProvider.PasswordChangeResult;
import com.ctms.infrastructure.portal.PortalUserProvider.PortalUser;
import com.ctms.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** portal 로그인 화면과 같은 문구 (loginProcess.php 의 $_fail_msg_F) */
    private static final String LOCKED_NOW =
            "Your account has been locked because you have failed to log in "
            + PortalUserProvider.LOGIN_FAIL_ID_LIMIT + " times. "
            + "Please reset your password or contact the administrator.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final PortalUserProvider portalUserProvider;
    private final RoleMappingService roleMappingService;

    /**
     * portal 을 먼저 확인한다 — portal 계정의 비밀번호·차단 여부·실패 횟수는 portal 이 원본.
     * <ul>
     *   <li>같은 IP 의 최근 실패가 많으면 portal 과 같은 규칙으로 차단</li>
     *   <li>portal 통과 → CTMS 계정에 연결(없으면 생성)하고 이름·portal 역할·직함을 동기화, 자동 역할 다시 계산(DB role_mapping 표)</li>
     *   <li>portal 계정이 잠김 → 거부. 비밀번호 틀림 → portal 이 실패 횟수를 올리고 5회째에 잠근다</li>
     *   <li>portal 에 없거나 거부 → portal 에 연결되지 않은 로컬 계정만 CTMS 비밀번호로 확인.
     *       portal 계정은 여기서 끝 — portal 에서 바꾼 비밀번호·차단이 바로 반영되도록</li>
     * </ul>
     * 최종 실패는 portal 의 user_login_fail 에 남겨 IP 제한에 합산한다 (portal 연동이 꺼져 있으면 기록 없음).
     * [portal 쓰기 보류 2026-11-24] 연동 1단계는 portal 을 읽기만 한다 — 실패 횟수·잠금·실패 기록은 하지 않는다
     * (JdbcPortalUserProvider 참고). portal 이 이미 잠근 계정·차단한 IP 는 그대로 막는다.
     *
     * @param clientIp 실제 접속 IP (프록시 뒤면 X-Forwarded-For 기준 — application.yml server.forward-headers-strategy)
     */
    @Transactional
    public String login(String email, String rawPassword, String clientIp) {
        boolean portalDown = false;
        LoginResult portal;
        try {
            if (portalUserProvider.isIpBlocked(clientIp)) {
                log.info("Login blocked by IP fail count: {} ({})", email, clientIp);
                throw new BusinessException(ErrorCode.LOGIN_IP_BLOCKED);
            }
            portal = portalUserProvider.authenticate(email, rawPassword);
        } catch (PortalUnavailableException e) {
            portal = LoginResult.of(LoginStatus.NOT_FOUND);
            portalDown = true;
        }

        if (portal.isSuccess()) {
            // 입력값이 portal 아이디일 수 있어 portal 이 돌려준 이메일로 먼저 찾는다
            PortalUser portalUser = portal.user();
            Optional<User> byEmail = userRepository.findByEmail(portalUser.email())
                    .or(() -> userRepository.findByEmail(email));
            return issueToken(requireActive(linkPortalAccount(byEmail, portalUser)));
        }
        if (portal.status() == LoginStatus.LOCKED) {
            // portal 과 같이 실패 기록은 남기지 않는다
            throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
        }

        // portal 계정이 아니거나 portal 이 거부 — portal 에 연결되지 않은 로컬 계정만 CTMS 비밀번호로 확인
        Optional<User> local = userRepository.findByEmail(email).filter(u -> u.getPortalUserId() == null);
        if (local.isEmpty() && portalDown) {
            throw new BusinessException(ErrorCode.PORTAL_UNAVAILABLE);
        }
        Optional<User> matched = local.filter(u -> passwordEncoder.matches(rawPassword, u.getPassword()));
        if (matched.isPresent()) {
            return issueToken(requireActive(matched.get()));
        }

        if (!portalDown) {
            portalUserProvider.recordLoginFailure(email, clientIp);
        }
        throw badCredentials(portal);
    }

    /** 이 계정의 토큰을 모두 끊는다 — 다른 기기에서 로그인한 것까지 */
    @Transactional
    public void logout(Long userId) {
        userRepository.findById(userId).ifPresent(User::revokeTokens);
    }

    /**
     * 본인 비밀번호 변경. portal 에 연결된 계정은 portal DB 의 비밀번호를 바꾸고(CTMS 에는 사본이 없음),
     * 로컬 계정은 CTMS 비밀번호를 바꾼다. 바꾸면 다른 곳의 토큰은 끊고 새 토큰을 돌려준다.
     */
    @Transactional
    public String changePassword(Long userId, String currentPassword, String newPassword) {
        validateNewPassword(currentPassword, newPassword);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        if (user.getPortalUserId() != null) {
            // [portal 쓰기 보류 2026-11-24] portal 계정 비밀번호는 portal 에서만 바꾼다
            throw new BusinessException(ErrorCode.PORTAL_PASSWORD_CHANGE_DISABLED);
            // PasswordChangeResult result;
            // try {
            //     result = portalUserProvider.changePassword(user.getPortalUserId(), currentPassword, newPassword);
            // } catch (PortalUnavailableException e) {
            //     throw new BusinessException(ErrorCode.PORTAL_UNAVAILABLE);
            // }
            // switch (result) {
            //     case CHANGED -> { }
            //     case CURRENT_PASSWORD_MISMATCH -> throw new BusinessException(ErrorCode.CURRENT_PASSWORD_INCORRECT);
            //     case ACCOUNT_UNAVAILABLE -> throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
            // }
        } else {
            if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
                throw new BusinessException(ErrorCode.CURRENT_PASSWORD_INCORRECT);
            }
            user.updatePassword(passwordEncoder.encode(newPassword));
        }

        user.revokeTokens();
        log.info("Password changed: userId={} (portal={})", userId, user.getPortalUserId() != null);
        return issueToken(user);
    }

    /**
     * portal 로그인은 비밀번호 앞뒤 공백을 지우고 역슬래시를 없앤 뒤 비교한다(getParam 의 trim + stripslashes).
     * 그런 문자가 든 비밀번호는 portal 화면에서 로그인할 수 없게 되므로 처음부터 받지 않는다.
     */
    private static void validateNewPassword(String currentPassword, String newPassword) {
        if (!newPassword.equals(newPassword.strip()) || newPassword.indexOf('\\') >= 0) {
            throw new BusinessException(ErrorCode.NEW_PASSWORD_INVALID);
        }
        if (newPassword.equals(currentPassword)) {
            throw new BusinessException(ErrorCode.NEW_PASSWORD_SAME);
        }
    }

    /** 비밀번호를 확인한 뒤에 검사함 — 비밀번호 없이 계정 존재·비활성 여부를 알 수 없도록 */
    private static User requireActive(User user) {
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.USER_INACTIVE);
        }
        return user;
    }

    private String issueToken(User user) {
        // CTMS 역할은 관리자가 지정하기 전까지 비어 있을 수 있다
        String role = user.getRole() != null ? user.getRole().name() : null;
        return jwtTokenProvider.generate(user.getId(), role, user.getTokenVersion());
    }

    /** portal 계정의 비밀번호가 틀렸으면 portal 화면처럼 남은 횟수나 잠김을 알려 준다 */
    private static BusinessException badCredentials(LoginResult portal) {
        // [portal 쓰기 보류 2026-11-24] portal 실패 횟수를 세지 않으므로 남은 횟수·잠김 안내 없이 같은 문구
        return new BusinessException(ErrorCode.BAD_CREDENTIALS);
        // if (portal.status() != LoginStatus.BAD_PASSWORD) {
        //     return new BusinessException(ErrorCode.BAD_CREDENTIALS);
        // }
        // if (portal.remainingAttempts() == 0) {
        //     return new BusinessException(ErrorCode.ACCOUNT_LOCKED, LOCKED_NOW);
        // }
        // return new BusinessException(ErrorCode.BAD_CREDENTIALS, ErrorCode.BAD_CREDENTIALS.getMessage()
        //         + " You have " + portal.remainingAttempts() + " attempt(s) remaining.");
    }

    /**
     * portal 사용자에 대응하는 CTMS 계정. portal_user_id 로 먼저 찾고, 없으면 같은 이메일의 로컬 계정을
     * 연결하고, 그것도 없으면 새로 만든다. CTMS 업무 역할(role)은 건드리지 않음 — 관리자가 지정
     */
    private User linkPortalAccount(Optional<User> byEmail, PortalUser portalUser) {
        Role autoRole = roleMappingService.current().map(portalUser.portalRole(), portalUser.jobTitle());
        Optional<User> linked = userRepository.findByPortalUserId(portalUser.portalUserId()).or(() -> byEmail);
        if (linked.isPresent()) {
            User user = linked.get();
            Role before = user.getRole();
            user.linkPortal(portalUser.portalUserId(), portalUser.fullName(),
                    portalUser.portalRole(), portalUser.jobTitle(), autoRole);
            if (before != user.getRole()) {
                log.info("CTMS role changed on portal login: {} {} -> {} (auto={}, override={})",
                        user.getEmail(), before, user.getRole(), autoRole, user.getRoleOverride());
            }
            return user;
        }

        log.info("Provisioning CTMS account from portal: {} (portalUserId={}, role={})",
                portalUser.email(), portalUser.portalUserId(), autoRole);
        return userRepository.save(User.builder()
                .email(portalUser.email())
                // portal 계정은 portal 로만 검증하므로 쓸 수 없는 값을 넣어 둔다 — 비밀번호 사본을 남기지 않음
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .name(portalUser.fullName())
                .portalUserId(portalUser.portalUserId())
                .portalRole(portalUser.portalRole())
                .jobTitle(portalUser.jobTitle())
                .autoRole(autoRole)  // portal 역할·직함으로 자동. 관리자가 CTMS 에서 바꾸면 그쪽이 우선
                .role(autoRole)
                .build());
    }
}
