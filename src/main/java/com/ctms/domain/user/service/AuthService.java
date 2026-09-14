package com.ctms.domain.user.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.portal.PortalUserProvider;
import com.ctms.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String BAD_CREDENTIALS = "이메일 또는 비밀번호가 올바르지 않습니다";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final PortalUserProvider portalUserProvider;

    @Transactional
    public String login(String email, String rawPassword) {
        User user = userRepository.findByEmail(email)
                .orElseGet(() -> provisionFromPortal(email, rawPassword));

        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.USER_INACTIVE);
        }
        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, BAD_CREDENTIALS);
        }

        // CTMS 역할은 관리자가 지정하기 전까지 비어 있을 수 있다
        String role = user.getRole() != null ? user.getRole().name() : null;
        return jwtTokenProvider.generate(user.getId(), role);
    }

    /**
     * portal 에서 검증 후 그 정보로 CTMS 계정을 생성
     * CTMS 업무 역할(role)은 비워 두고 관리자가 지정
     */
    private User provisionFromPortal(String email, String rawPassword) {
        PortalUserProvider.PortalUser portalUser = portalUserProvider
                .authenticate(email, rawPassword)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, BAD_CREDENTIALS));

        log.info("Provisioning CTMS account from portal: {} (portalUserId={})",
                email, portalUser.portalUserId());

        return userRepository.save(User.builder()
                .email(portalUser.email())
                .password(passwordEncoder.encode(rawPassword))
                .name(portalUser.fullName())
                .portalUserId(portalUser.portalUserId())
                .portalRole(portalUser.portalRole())
                .jobTitle(portalUser.jobTitle())
                .role(null)          // CTMS 역할은 관리자가 지정
                .build());
    }
}
