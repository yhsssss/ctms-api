package com.ctms.infrastructure.portal;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * portal 연동이 꺼져 있을 때 쓰이는 기본 구현. 항상 빈 결과를 돌려주므로
 * 로그인은 CTMS 에 이미 있는 계정으로만 된다.
 *
 * {@code portal.enabled=true} 이면 {@link JdbcPortalUserProvider} 가 대신 쓰인다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "portal.enabled", havingValue = "false", matchIfMissing = true)
public class DisabledPortalUserProvider implements PortalUserProvider {

    @Override
    public Optional<PortalUser> authenticate(String loginId, String rawPassword) {
        log.debug("Portal lookup skipped (portal.enabled=false): {}", loginId);
        return Optional.empty();
    }
}
