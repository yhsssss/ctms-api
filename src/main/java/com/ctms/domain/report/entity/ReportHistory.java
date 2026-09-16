package com.ctms.domain.report.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

/**
 * 리포트 감사 추적 — 누가, 언제, 무엇을, 어느 상태에서 어느 상태로.
 * 행마다 한 행위이며 수정되지 않음 (append-only).
 */
@Entity
@Table(name = "report_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportHistory extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    /** CRA든 PM이든 실제로 수행한 사용자 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id", nullable = false)
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReportAction action;

    /** 생성처럼 이전 상태가 없는 행위는 null */
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 30)
    private ReportStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 30)
    private ReportStatus toStatus;

    @Column(name = "comment_text", columnDefinition = "TEXT")
    private String commentText;

    public static ReportHistory of(Report report, User actor, ReportAction action,
                                   ReportStatus fromStatus, ReportStatus toStatus, String commentText) {
        ReportHistory h = new ReportHistory();
        h.report = report;
        h.actor = actor;
        h.action = action;
        h.fromStatus = fromStatus;
        h.toStatus = toStatus;
        h.commentText = commentText;
        return h;
    }
}
