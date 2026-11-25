package com.ctms.domain.user.entity;

public enum Role {
    ADMIN, PM, CRA, DM,
    /**
     * portal 매핑에 해당하지 않는 사용자의 기본 역할 (2026-11-25).
     * 볼 수 있는 범위는 아직 정하지 않았다 — 정할 때까지 어느 권한 목록에도 넣지 않아 역할 없음과 같다
     */
    VIEWER
}
