package com.ctms.domain.user.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.portal.PortalUnavailableException;
import com.ctms.infrastructure.portal.PortalUserProvider;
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

    private static final String BAD_CREDENTIALS = "이메일 또는 비밀번호가 올바르지 않습니다";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final PortalUserProvider portalUserProvider;

    /**
     * portal 을 먼저 확인한다 — portal 계정의 비밀번호·차단 여부는 portal 이 원본.
     * <ul>
     *   <li>portal 통과 → CTMS 계정에 연결(없으면 생성)하고 이름·portal 역할·직함을 동기화</li>
     *   <li>portal 거부 → portal 에 연결되지 않은 로컬 계정만 CTMS 비밀번호로 확인.
     *       portal 계정은 여기서 끝 — portal 에서 바꾼 비밀번호·차단이 바로 반영되도록</li>
     * </ul>
     */
    @Transactional
    public String login(String email, String rawPassword) {
        Optional<User> existing = userRepository.findByEmail(email);

        Optional<PortalUser> portalUser;
        boolean portalDown = false;
        try {
            portalUser = portalUserProvider.authenticate(email, rawPassword);
        } catch (PortalUnavailableException e) {
            portalUser = Optional.empty();
            portalDown = true;
        }

        User user;
        if (portalUser.isPresent()) {
            user = linkPortalAccount(existing, portalUser.get());
        } else {
            Optional<User> local = existing.filter(u -> u.getPortalUserId() == null);
            if (local.isEmpty() && portalDown) {
                throw new BusinessException(ErrorCode.PORTAL_UNAVAILABLE);
            }
            user = local
                    .filter(u -> passwordEncoder.matches(rawPassword, u.getPassword()))
                    .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, BAD_CREDENTIALS));
        }

        // 비밀번호를 확인한 뒤에 검사함 — 비밀번호 없이 계정 존재·비활성 여부를 알 수 없도록
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.USER_INACTIVE);
        }

        // CTMS 역할은 관리자가 지정하기 전까지 비어 있을 수 있다
        String role = user.getRole() != null ? user.getRole().name() : null;
        return jwtTokenProvider.generate(user.getId(), role);
    }

    /**
     * portal 사용자에 대응하는 CTMS 계정. portal_user_id 로 먼저 찾고, 없으면 같은 이메일의 로컬 계정을
     * 연결하고, 그것도 없으면 새로 만든다. CTMS 업무 역할(role)은 건드리지 않음 — 관리자가 지정
     */
    private User linkPortalAccount(Optional<User> byEmail, PortalUser portalUser) {
        Optional<User> linked = userRepository.findByPortalUserId(portalUser.portalUserId()).or(() -> byEmail);
        if (linked.isPresent()) {
            User user = linked.get();
            user.linkPortal(portalUser.portalUserId(), portalUser.fullName(),
                    portalUser.portalRole(), portalUser.jobTitle());
            return user;
        }

        log.info("Provisioning CTMS account from portal: {} (portalUserId={})",
                portalUser.email(), portalUser.portalUserId());
        return userRepository.save(User.builder()
                .email(portalUser.email())
                // portal 계정은 portal 로만 검증하므로 쓸 수 없는 값을 넣어 둔다 — 비밀번호 사본을 남기지 않음
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .name(portalUser.fullName())
                .portalUserId(portalUser.portalUserId())
                .portalRole(portalUser.portalRole())
                .jobTitle(portalUser.jobTitle())
                .role(null)          // CTMS 역할은 관리자가 지정
                .build());
    }
}
