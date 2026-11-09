package com.ctms.infrastructure.portal;

import java.util.Optional;

/**
 * 외부 portal 사용자 조회
 *
 * 로그인할 때마다 먼저 호출된다 — portal 계정의 비밀번호·차단 여부는 portal 이 원본이다.
 * 구현: {@link JdbcPortalUserProvider} (portal DB 직접 조회), 꺼져 있으면 {@link DisabledPortalUserProvider}
 */
public interface PortalUserProvider {

    /**
     * portal 에서 로그인 id(=이메일)+비밀번호를 검증하고 사용자 정보를 반환한다.
     * 계정이 없거나, 비밀번호가 틀리거나, 차단(revoked/locked)됐으면 {@code Optional.empty()} —
     * 셋을 구분해 노출하지 않는다.
     *
     * @throws PortalUnavailableException portal 에 닿지 못한 경우
     */
    Optional<PortalUser> authenticate(String loginId, String rawPassword);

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
