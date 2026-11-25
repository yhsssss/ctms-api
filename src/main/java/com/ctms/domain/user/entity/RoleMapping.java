package com.ctms.domain.user.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * portal 역할·직함 → CTMS 자동 역할 매핑 한 줄 (2026-11-25). 화면 없이 SQL 로 직접 고친다 — CTMS 는 읽기만.
 * 값을 문자열로 받는 이유: 손으로 넣은 잘못된 값 하나가 로그인 전체를 막지 않게, 읽을 때 걸러낸다
 * ({@link com.ctms.domain.user.service.PortalRoleMapping}).
 */
@Entity
@Immutable
@Table(name = "role_mapping")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoleMapping {

    @Id
    private Long id;

    /** PORTAL_ROLE (portal user.role) 또는 JOB_TITLE (portal user.job_title) */
    @Column(name = "match_field", nullable = false, length = 20)
    private String matchField;

    @Column(name = "match_value", nullable = false, length = 100)
    private String matchValue;

    /** ADMIN / PM / CRA / DM / VIEWER */
    @Column(nullable = false, length = 10)
    private String role;

    public RoleMapping(Long id, String matchField, String matchValue, String role) {
        this.id = id;
        this.matchField = matchField;
        this.matchValue = matchValue;
        this.role = role;
    }
}
