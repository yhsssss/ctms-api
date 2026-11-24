package com.ctms.infrastructure.portal;

/**
 * 외부 portal 사용자 조회·갱신
 *
 * 로그인할 때마다 먼저 호출된다 — portal 계정의 비밀번호·차단 여부는 portal 이 원본이다.
 * 로그인 실패 횟수·잠금·IP 제한도 portal 의 규칙(loginProcess.php)과 테이블을 그대로 쓴다 —
 * CTMS 에서 틀린 횟수도 portal 계정 잠금에 합산된다.
 * [portal 쓰기 보류 2026-11-24] 연동 1단계는 읽기만 — 구현의 쓰기 부분은 주석 처리되어 있다.
 *
 * 구현: {@link JdbcPortalUserProvider} (portal DB 직접 조회·갱신), 꺼져 있으면 {@link DisabledPortalUserProvider}
 */
public interface PortalUserProvider {

    /** portal 과 같은 값 — 계정 잠금까지 연속 실패 횟수 */
    int LOGIN_FAIL_ID_LIMIT = 5;
    /** portal 과 같은 값 — 같은 IP 에서 {@link #LOGIN_FAIL_IP_WINDOW_MINUTES}분 안에 이 횟수를 넘으면 차단 */
    int LOGIN_FAIL_IP_LIMIT = 10;
    int LOGIN_FAIL_IP_WINDOW_MINUTES = 10;

    /**
     * 같은 IP 의 최근 로그인 실패가 한도를 넘었는지 (portal 의 user_login_fail 기준)
     *
     * @throws PortalUnavailableException portal 에 닿지 못한 경우
     */
    boolean isIpBlocked(String ip);

    /**
     * portal 에서 로그인 id(=이메일)+비밀번호를 검증한다.
     * 비밀번호가 틀리면 portal 계정의 fail_count 를 올리고, 한도에 닿으면 잠근다(locked=Y).
     * 성공하면 fail_count 를 0 으로 되돌린다.
     *
     * @throws PortalUnavailableException portal 에 닿지 못한 경우
     */
    LoginResult authenticate(String loginId, String rawPassword);

    /**
     * 로그인 실패 한 건을 portal 의 user_login_fail 에 남긴다 (IP 제한 집계용).
     * 기록하지 못해도 로그인 응답은 바뀌지 않으므로 예외를 던지지 않는다.
     */
    void recordLoginFailure(String loginId, String ip);

    /**
     * portal 계정의 비밀번호를 바꾼다. 현재 비밀번호가 맞을 때만 바꾼다.
     *
     * @throws PortalUnavailableException portal 에 닿지 못했거나 연동이 꺼져 있는 경우
     */
    PasswordChangeResult changePassword(long portalUserId, String currentRawPassword, String newRawPassword);

    enum LoginStatus {
        SUCCESS,
        /** portal 에 없는 id */
        NOT_FOUND,
        /** portal 에서 탈퇴(revoked) 처리된 계정 */
        REVOKED,
        /** 이미 잠긴 계정 — 비밀번호를 확인하지 않는다 (portal 과 같음) */
        LOCKED,
        /** 비밀번호 틀림. 이번 실패로 잠겼으면 remainingAttempts 가 0 */
        BAD_PASSWORD
    }

    record LoginResult(LoginStatus status, PortalUser user, int remainingAttempts) {
        public static LoginResult success(PortalUser user) { return new LoginResult(LoginStatus.SUCCESS, user, 0); }
        public static LoginResult of(LoginStatus status) { return new LoginResult(status, null, 0); }
        public static LoginResult badPassword(int remaining) {
            return new LoginResult(LoginStatus.BAD_PASSWORD, null, remaining);
        }
        public boolean isSuccess() { return status == LoginStatus.SUCCESS; }
    }

    enum PasswordChangeResult {
        CHANGED,
        /** 현재 비밀번호가 틀림 (또는 그 사이 다른 곳에서 바뀜) */
        CURRENT_PASSWORD_MISMATCH,
        /** 잠겼거나 탈퇴했거나 portal 에서 지워진 계정 */
        ACCOUNT_UNAVAILABLE
    }

    /** portal 에서 가져오는 필드. 비밀번호 해시는 넘기지 않는다 */
    record PortalUser(
            Long portalUserId,
            String email,
            String firstName,
            String lastName,
            String portalRole,
            String jobTitle
    ) {
        public String fullName() {
            String first = firstName == null ? "" : firstName.trim();
            String last  = lastName  == null ? "" : lastName.trim();
            String joined = (first + " " + last).trim();
            return joined.isEmpty() ? email : joined;
        }
    }
}
