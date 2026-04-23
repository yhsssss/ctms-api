package com.ctms.domain.report.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "REPORT_REVIEW_LOG")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportReviewLog extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pm_id", nullable = false)
    private User pm;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReviewAction action;

    @Column(name = "comment_text", columnDefinition = "TEXT")
    private String commentText;

    public static ReportReviewLog of(Report report, User pm, ReviewAction action, String commentText) {
        ReportReviewLog log = new ReportReviewLog();
        log.report = report;
        log.pm = pm;
        log.action = action;
        log.commentText = commentText;
        return log;
    }
}
