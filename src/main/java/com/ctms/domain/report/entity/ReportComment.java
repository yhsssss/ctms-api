package com.ctms.domain.report.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "report_comment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportComment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    @Column(name = "deleted_dttm")
    private LocalDateTime deletedDttm;

    @Column(name = "deleted_user_id")
    private Long deletedUserId;

    public static ReportComment of(Report report, User author, String content) {
        ReportComment c = new ReportComment();
        c.report = report;
        c.author = author;
        c.content = content;
        return c;
    }

    /** 행을 지우지 않고 표시만 함 */
    public void softDelete(Long actorId) {
        this.deleted = true;
        this.deletedDttm = LocalDateTime.now();
        this.deletedUserId = actorId;
    }
}
