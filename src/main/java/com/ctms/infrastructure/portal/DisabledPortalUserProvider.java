package com.ctms.infrastructure.portal;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * portal 연동이 꺼져 있을 때 쓰이는 기본 구현. 어떤 id 도 portal 에 없는 것으로 보므로
 * 로그인은 CTMS 에 이미 있는 계정으로만 된다. 실패 횟수·IP 제한도 portal 에 기록되지 않는다.
 *
 * {@code portal.enabled=true} 이면 {@link JdbcPortalUserProvider} 가 대신 쓰인다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "portal.enabled", havingValue = "false", matchIfMissing = true)
public class DisabledPortalUserProvider implements PortalUserProvider {

    @Override
    public boolean isIpBlocked(String ip) {
        return false;
    }

    @Override
    public LoginResult authenticate(String loginId, String rawPassword) {
        log.debug("Portal lookup skipped (portal.enabled=false): {}", loginId);
        return LoginResult.of(LoginStatus.NOT_FOUND);
    }

    @Override
    public void recordLoginFailure(String loginId, String ip) {
        // 기록할 곳이 없음
    }

    /** portal 에 연결된 계정인데 연동이 꺼져 있으면 비밀번호를 바꿀 곳이 없다 */
    @Override
    public PasswordChangeResult changePassword(long portalUserId, String currentRawPassword, String newRawPassword) {
        throw new PortalUnavailableException(new IllegalStateException("portal.enabled=false"));
    }
}
