package com.ctms.infrastructure.portal;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * portal DB(epassc5_kcrn_portal)의 user 테이블을 직접 읽어 검증한다.
 * 판정 규칙은 portal 의 loginProcess.php 와 같다 — id 로 찾고, revoked/locked 면 거부, MD5 비교.
 *
 * 읽기 전용이다. portal 의 실패 횟수(fail_count)·잠금은 건드리지 않는다.
 *
 * DataSource 를 빈으로 등록하지 않는 이유: 두 번째 DataSource 빈이 생기면
 * Spring Boot 가 CTMS 본 DataSource 자동 구성을 건너뛴다
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "portal.enabled", havingValue = "true")
public class JdbcPortalUserProvider implements PortalUserProvider {

    private static final String FIND_BY_ID = """
            SELECT idx, id, password, first_name, last_name, email, role, job_title, locked, revoked
            FROM user
            WHERE id = ?
            """;

    private final HikariDataSource dataSource;
    private final JdbcTemplate jdbc;

    public JdbcPortalUserProvider(@Value("${portal.datasource.url}") String url,
                                  @Value("${portal.datasource.username}") String username,
                                  @Value("${portal.datasource.password}") String password) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("portal");
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setReadOnly(true);
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(5_000);
        // 기동 시 portal 이 내려가 있어도 CTMS 는 떠야 한다 — 로컬 계정 로그인은 portal 없이 된다
        config.setInitializationFailTimeout(-1);
        this.dataSource = new HikariDataSource(config);
        this.jdbc = new JdbcTemplate(dataSource);
        log.info("Portal user provider enabled: {}", url);
    }

    @PreDestroy
    public void close() {
        dataSource.close();
    }

    @Override
    public Optional<PortalUser> authenticate(String loginId, String rawPassword) {
        List<PortalRow> rows;
        try {
            rows = jdbc.query(FIND_BY_ID, (rs, i) -> new PortalRow(
                    rs.getLong("idx"), rs.getString("id"), rs.getString("password"),
                    rs.getString("first_name"), rs.getString("last_name"), rs.getString("email"),
                    rs.getString("role"), rs.getString("job_title"),
                    rs.getString("locked"), rs.getString("revoked")), loginId);
        } catch (DataAccessException e) {
            log.error("Portal DB lookup failed", e);
            throw new PortalUnavailableException(e);
        }
        if (rows.isEmpty()) return Optional.empty();

        PortalRow row = rows.get(0);
        if ("Y".equals(row.revoked()) || "Y".equals(row.locked())) {
            log.info("Portal login refused (revoked={}, locked={}): {}", row.revoked(), row.locked(), loginId);
            return Optional.empty();
        }
        if (row.password() == null || !row.password().equalsIgnoreCase(md5(rawPassword))) {
            return Optional.empty();
        }
        // email 이 비어 있는 portal 계정도 있을 수 있어 로그인 id 로 대신함 (portal 은 id 에 이메일을 넣는다)
        String email = StringUtils.hasText(row.email()) ? row.email().trim() : row.id();
        return Optional.of(new PortalUser(row.idx(), email, row.firstName(), row.lastName(),
                row.role(), row.jobTitle()));
    }

    /** portal 은 MD5(평문) 을 소문자 hex 로 저장한다 */
    private static String md5(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record PortalRow(long idx, String id, String password, String firstName, String lastName,
                             String email, String role, String jobTitle, String locked, String revoked) {}
}
