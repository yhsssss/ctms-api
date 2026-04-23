package com.ctms.common;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * 이력성 테이블(REVIEW_LOG, ATTACHMENT 등)용 — create 필드만 관리
 */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseCreateOnlyEntity {

    @CreatedDate
    @Column(name = "create_dttm", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createDttm;

    @CreatedBy
    @Column(name = "create_user_id", nullable = false, updatable = false)
    private Long createUserId;
}
