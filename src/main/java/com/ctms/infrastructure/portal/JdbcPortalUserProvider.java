package com.ctms.infrastructure.portal;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * portal DB(epassc5_kcrn_portal)의 user / user_login_fail 테이블을 직접 읽고 쓴다.
 * 판정 규칙은 portal 의 loginProcess.php 와 같다:
 * <ol>
 *   <li>같은 IP 의 최근 10분 실패가 10건을 넘으면 차단</li>
 *   <li>계정 찾기 — CTMS 로그인 화면은 이메일을 받으므로 portal 과 달리 <b>email 로 먼저</b> 찾는다
 *       (2026-11-24, portal 로그인 아이디가 이메일이 아닌 직원이 있음). {@link #findLoginRow} 참고.
 *       없거나 revoked 면 실패</li>
 *   <li>locked 면 비밀번호를 보지 않고 거부</li>
 *   <li>MD5 비교. 틀리면 fail_count + 1, 5회째에 locked=Y</li>
 *   <li>맞으면 fail_count = 0</li>
 * </ol>
 *
 * 쓰는 컬럼: user.password / fail_count / locked / locked_dt, user_login_fail(id, ip, fail_datetime).
 * portal DB 계정에 이 컬럼들의 UPDATE·INSERT 권한이 있어야 한다.
 *
 * [portal 쓰기 보류 2026-11-24] 연동 1단계는 portal DB 를 읽기만 한다 (portal DB 계정도 SELECT 만).
 * 실패 횟수·잠금·실패 기록·비밀번호 변경 쓰기는 주석 처리해 두었다 — 다시 켤 때 이 표시로 찾는다.
 * (다시 켤 때: 주석 안의 jdbc 호출은 withPortalConnection 안으로 옮기고, 연결의 읽기 전용 설정을 풀어야 한다)
 * 읽기는 그대로: 사용자 조회, 잠김·탈퇴 확인, 같은 IP 의 최근 실패 건수(portal 화면에서 쌓인 것).
 *
 * 연결 (2026-11-25): 연결 풀을 두지 않는다. portal 을 볼 때마다 연결을 새로 열고, 끝나면 바로 닫는다 —
 * 평소에는 portal DB 연결이 하나도 없다 (cPanel DB 계정의 동시 연결 수 제한, CTMS DB 와 같은 계정).
 * 동시에 여는 연결은 최대 {@code portal.datasource.max-connections}개(기본 1) — 넘으면 차례를 기다린다.
 * DataSource 빈으로 등록하지 않는 것도 의도: 두 번째 DataSource 빈이 생기면 Spring Boot 가
 * CTMS 본 DataSource 자동 구성을 건너뛴다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "portal.enabled", havingValue = "true")
public class JdbcPortalUserProvider implements PortalUserProvider {

    private static final String FIND_BY_ID = """
            SELECT idx, id, password, first_name, last_name, email, role, job_title, locked, revoked, fail_count
            FROM user
            WHERE id = ?
            """;
    /** portal 의 email 칸은 중복·앞뒤 공백·대소문자 섞임이 있을 수 있어 정리해서 비교한다 (UNIQUE 아님) */
    private static final String FIND_BY_EMAIL = """
            SELECT idx, id, password, first_name, last_name, email, role, job_title, locked, revoked, fail_count
            FROM user
            WHERE LOWER(TRIM(email)) = LOWER(?)
            """;
    private static final String FIND_BY_IDX = """
            SELECT idx, id, password, first_name, last_name, email, role, job_title, locked, revoked, fail_count
            FROM user
            WHERE idx = ?
            """;
    private static final String COUNT_IP_FAILS = """
            SELECT COUNT(*) FROM user_login_fail
            WHERE ip = ? AND fail_datetime >= (NOW() - INTERVAL %d MINUTE)
            """.formatted(LOGIN_FAIL_IP_WINDOW_MINUTES);
    private static final String INSERT_FAIL =
            "INSERT INTO user_login_fail (id, ip, fail_datetime) VALUES (?, ?, ?)";
    private static final String INCREASE_FAIL_COUNT =
            "UPDATE user SET fail_count = ? WHERE idx = ?";
    private static final String LOCK =
            "UPDATE user SET fail_count = ?, locked = 'Y', locked_dt = ? WHERE idx = ?";
    private static final String RESET_FAIL_COUNT =
            "UPDATE user SET fail_count = 0 WHERE idx = ?";
    /** 현재 해시를 조건에 넣어, 확인한 뒤 다른 곳에서 바뀌었으면 덮어쓰지 않는다 */
    private static final String UPDATE_PASSWORD =
            "UPDATE user SET password = ? WHERE idx = ? AND password = ?";

    /** portal 은 America/New_York 시각을 문자열로 남긴다 (common_data.php 의 $c_est_dt) */
    private static final ZoneId PORTAL_ZONE = ZoneId.of("America/New_York");
    private static final DateTimeFormatter PORTAL_DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 연결 차례를 기다리는 최대 시간 — 넘으면 portal 응답 없음으로 본다 */
    private static final int WAIT_FOR_CONNECTION_SECONDS = 5;
    /** 쿼리 하나의 응답 상한 */
    private static final int QUERY_TIMEOUT_SECONDS = 5;

    private final String url;
    private final Properties connectionProperties = new Properties();
    private final Semaphore connectionPermits;

    public JdbcPortalUserProvider(@Value("${portal.datasource.url}") String url,
                                  @Value("${portal.datasource.username}") String username,
                                  @Value("${portal.datasource.password}") String password,
                                  @Value("${portal.datasource.max-connections:1}") int maxConnections) {
        this.url = url;
        connectionProperties.setProperty("user", username);
        connectionProperties.setProperty("password", password);
        // 접속 시도 3초, 응답 5초 — portal DB 가 멈춰도 로그인 요청이 끝없이 기다리지 않게
        connectionProperties.setProperty("connectTimeout", "3000");
        connectionProperties.setProperty("socketTimeout", "5000");
        this.connectionPermits = new Semaphore(Math.max(maxConnections, 1), true);
        // 기동 때는 접속하지 않는다 — portal 이 내려가 있어도 CTMS 는 뜬다
        log.info("Portal user provider enabled: {} (connect per use, max {} at a time)", url, maxConnections);
    }

    /**
     * portal 연결을 하나 열어 일을 시키고 바로 닫는다. 한 번 호출 안의 쿼리들은 같은 연결을 쓴다.
     * 연결은 읽기 전용 — 연동 1단계는 읽기만 (DB 계정 권한도 SELECT 만).
     *
     * @throws PortalUnavailableException 연결 차례를 못 받았거나 접속에 실패한 경우
     */
    private <T> T withPortalConnection(Function<JdbcTemplate, T> work) {
        try {
            if (!connectionPermits.tryAcquire(WAIT_FOR_CONNECTION_SECONDS, TimeUnit.SECONDS)) {
                log.error("Portal DB: no connection slot within {}s", WAIT_FOR_CONNECTION_SECONDS);
                throw new PortalUnavailableException(new IllegalStateException("Portal connections are busy"));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PortalUnavailableException(e);
        }
        try (Connection connection = DriverManager.getConnection(url, connectionProperties)) {
            connection.setReadOnly(true);
            JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            jdbc.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            return work.apply(jdbc);
        } catch (SQLException e) {
            log.error("Portal DB connection failed", e);
            throw new PortalUnavailableException(e);
        } finally {
            connectionPermits.release();
        }
    }

    @Override
    public boolean isIpBlocked(String ip) {
        if (!StringUtils.hasText(ip)) return false;
        try {
            Integer count = withPortalConnection(jdbc -> jdbc.queryForObject(COUNT_IP_FAILS, Integer.class, ip));
            return count != null && count > LOGIN_FAIL_IP_LIMIT;   // portal 도 '초과' 로 판정
        } catch (DataAccessException e) {
            log.error("Portal login-fail lookup failed", e);
            throw new PortalUnavailableException(e);
        }
    }

    @Override
    public LoginResult authenticate(String loginId, String rawPassword) {
        try {
            Optional<PortalRow> found = withPortalConnection(jdbc -> findLoginRow(jdbc, loginId));
            if (found.isEmpty()) return LoginResult.of(LoginStatus.NOT_FOUND);

            PortalRow row = found.get();
            if ("Y".equals(row.revoked())) {
                log.info("Portal login refused (revoked): {}", loginId);
                return LoginResult.of(LoginStatus.REVOKED);
            }
            if ("Y".equals(row.locked())) {
                log.info("Portal login refused (locked): {}", loginId);
                return LoginResult.of(LoginStatus.LOCKED);
            }

            if (!row.passwordMatches(rawPassword)) {
                // [portal 쓰기 보류 2026-11-24] 실패 횟수를 올리지 않으므로 남은 횟수도 알려 주지 않는다
                // int failCount = row.failCount() + 1;
                // int remaining = Math.max(LOGIN_FAIL_ID_LIMIT - failCount, 0);
                // if (remaining == 0) {
                //     jdbc.update(LOCK, failCount, portalNow(), row.idx());
                //     log.info("Portal account locked after {} failed logins: {}", failCount, loginId);
                // } else {
                //     jdbc.update(INCREASE_FAIL_COUNT, failCount, row.idx());
                // }
                // return LoginResult.badPassword(remaining);
                return LoginResult.of(LoginStatus.BAD_PASSWORD);
            }

            // [portal 쓰기 보류 2026-11-24]
            // if (row.failCount() != 0) {
            //     jdbc.update(RESET_FAIL_COUNT, row.idx());
            // }
            return LoginResult.success(row.toPortalUser());
        } catch (DataAccessException e) {
            log.error("Portal DB login check failed", e);
            throw new PortalUnavailableException(e);
        }
    }

    /**
     * 로그인 화면 입력값(이메일)으로 portal 계정 하나를 정한다.
     * <ol>
     *   <li>email 이 같은 계정 중 탈퇴하지 않은 계정이 딱 하나면 그 계정 (잠긴 계정 포함 — 잠김으로 거부된다)</li>
     *   <li>아니면 로그인 아이디(id)가 입력값과 같은 계정 — id 는 portal 에서 하나뿐이다
     *       (email 칸이 비었거나, 같은 email 의 활성 계정이 둘 이상인 경우)</li>
     *   <li>아니면 email 이 같은 탈퇴 계정 — 탈퇴로 거부된다</li>
     *   <li>그래도 없으면 없음</li>
     * </ol>
     * 같은 email 의 활성 계정이 둘 이상이면 어느 계정인지 알 수 없으므로 email 로는 고르지 않는다.
     */
    private Optional<PortalRow> findLoginRow(JdbcTemplate jdbc, String loginId) {
        String input = phpTrim(loginId);
        List<PortalRow> byEmail = input.isEmpty() ? List.of() : jdbc.query(FIND_BY_EMAIL, PortalRow.MAPPER, input);
        List<PortalRow> active = byEmail.stream().filter(r -> !"Y".equals(r.revoked())).toList();
        if (active.size() == 1) return Optional.of(active.get(0));
        if (active.size() > 1) {
            log.warn("Portal login: {} active portal accounts share this email, falling back to login id: {}",
                    active.size(), input);
        }

        List<PortalRow> byId = jdbc.query(FIND_BY_ID, PortalRow.MAPPER, input);   // portal 도 아이디를 trim 해서 찾는다
        if (!byId.isEmpty()) return Optional.of(byId.get(0));
        if (active.isEmpty() && !byEmail.isEmpty()) return Optional.of(byEmail.get(0));
        return Optional.empty();
    }

    @Override
    public void recordLoginFailure(String loginId, String ip) {
        // [portal 쓰기 보류 2026-11-24] portal 의 user_login_fail 에 남기지 않는다
        // try {
        //     jdbc.update(INSERT_FAIL, loginId, ip, portalNow());
        // } catch (DataAccessException e) {
        //     // 기록을 못 해도 로그인 결과는 이미 정해졌다 — IP 집계만 한 건 빠진다
        //     log.error("Portal login-fail insert failed: {}", loginId, e);
        // }
    }

    @Override
    public PasswordChangeResult changePassword(long portalUserId, String currentRawPassword, String newRawPassword) {
        // [portal 쓰기 보류 2026-11-24] AuthService 가 portal 계정 비밀번호 변경을 막아 여기까지 오지 않는다.
        // 다시 켤 때 아래 줄을 지우고 AuthService.changePassword 의 portal 분기를 되살린다
        throw new UnsupportedOperationException("Portal password change is disabled (portal writes on hold)");
        /*
        try {
            List<PortalRow> rows = jdbc.query(FIND_BY_IDX, PortalRow.MAPPER, portalUserId);
            if (rows.isEmpty()) return PasswordChangeResult.ACCOUNT_UNAVAILABLE;

            PortalRow row = rows.get(0);
            if ("Y".equals(row.revoked()) || "Y".equals(row.locked())) {
                return PasswordChangeResult.ACCOUNT_UNAVAILABLE;
            }
            if (!row.passwordMatches(currentRawPassword)) {
                return PasswordChangeResult.CURRENT_PASSWORD_MISMATCH;
            }
            int updated = jdbc.update(UPDATE_PASSWORD, md5(loginForm(newRawPassword)), row.idx(), row.password());
            if (updated == 0) return PasswordChangeResult.CURRENT_PASSWORD_MISMATCH;

            log.info("Portal password changed from CTMS (portalUserId={})", portalUserId);
            return PasswordChangeResult.CHANGED;
        } catch (DataAccessException e) {
            log.error("Portal password change failed (portalUserId={})", portalUserId, e);
            throw new PortalUnavailableException(e);
        }
        */
    }

    private static String portalNow() {
        return ZonedDateTime.now(PORTAL_ZONE).format(PORTAL_DT);
    }

    /**
     * portal 로그인 화면이 비밀번호를 해시하기 전에 거치는 변환.
     * getParam() 의 trim + stripslashes (htmlspecialchars 는 loginProcess.php 가 되돌린다)
     */
    static String loginForm(String raw) {
        String t = phpTrim(raw);
        StringBuilder b = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c != '\\') {
                b.append(c);
            } else if (i + 1 < t.length()) {
                char next = t.charAt(++i);
                b.append(next == '0' ? '\0' : next);   // PHP stripslashes: "\0" → NUL
            }
        }
        return b.toString();
    }

    /** PHP trim() 기본 문자: 공백, \t, \n, \r, \0, \x0B */
    private static String phpTrim(String s) {
        int start = 0, end = s.length();
        while (start < end && isPhpTrimChar(s.charAt(start))) start++;
        while (end > start && isPhpTrimChar(s.charAt(end - 1))) end--;
        return s.substring(start, end);
    }

    private static boolean isPhpTrimChar(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\0' || c == '\u000B';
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
                             String email, String role, String jobTitle, String locked, String revoked,
                             int failCount) {

        static final org.springframework.jdbc.core.RowMapper<PortalRow> MAPPER = (rs, i) -> new PortalRow(
                rs.getLong("idx"), rs.getString("id"), rs.getString("password"),
                rs.getString("first_name"), rs.getString("last_name"), rs.getString("email"),
                rs.getString("role"), rs.getString("job_title"),
                rs.getString("locked"), rs.getString("revoked"),
                rs.getInt("fail_count"));   // NULL 이면 0

        boolean passwordMatches(String rawPassword) {
            return password != null && password.equalsIgnoreCase(md5(loginForm(rawPassword)));
        }

        PortalUser toPortalUser() {
            // email 이 비어 있는 portal 계정도 있을 수 있어 로그인 id 로 대신함 (portal 은 id 에 이메일을 넣는다)
            String mail = StringUtils.hasText(email) ? email.trim() : id;
            return new PortalUser(idx, mail, firstName, lastName, role, jobTitle);
        }
    }
}
