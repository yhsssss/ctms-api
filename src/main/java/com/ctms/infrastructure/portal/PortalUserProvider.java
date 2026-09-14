package com.ctms.infrastructure.portal;

import java.util.Optional;

/**
 * 외부 portal 사용자 조회
 *
 * CTMS 에 계정이 없는 사람이 로그인을 시도할 때만 호출된다. 접근 수단(portal DB 직접 조회 /
 * portal 인증 API)이 아직 정해지지 않아 인터페이스로 분리
 */
public interface PortalUserProvider {

    /**
     * portal 에서 이메일+비밀번호를 검증하고 사용자 정보를 반환한다.
     * 계정이 없거나 비밀번호가 틀리면 {@code Optional.empty()} — 둘을 구분해 노출하지 않는다.
     */
    Optional<PortalUser> authenticate(String email, String rawPassword);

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
