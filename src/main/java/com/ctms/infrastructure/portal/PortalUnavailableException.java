package com.ctms.infrastructure.portal;

/** portal 에 닿지 못함 — 계정이 없거나 비밀번호가 틀린 것과 구분해야 함 */
public class PortalUnavailableException extends RuntimeException {

    public PortalUnavailableException(Throwable cause) {
        super("Portal is unavailable", cause);
    }
}
