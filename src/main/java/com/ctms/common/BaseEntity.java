package com.ctms.common;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    @CreatedDate
    @Column(name = "create_dttm", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createDttm;

    @LastModifiedDate
    @Column(name = "update_dttm", columnDefinition = "DATETIME(6)")
    private LocalDateTime updateDttm;

    @CreatedBy
    @Column(name = "create_user_id", nullable = false, updatable = false)
    private Long createUserId;

    @LastModifiedBy
    @Column(name = "update_user_id")
    private Long updateUserId;
}
