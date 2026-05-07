package com.ctms.domain.report.entity;

import com.ctms.domain.template.entity.TemplateQuestion;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "report_answer",
        uniqueConstraints = @UniqueConstraint(name = "uk_answer_report_question",
                columnNames = {"report_id", "question_id"}))
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private TemplateQuestion question;

    @Column(name = "response", length = 10)
    private String response;   // Y / N / N/A 선택값 (nullable)

    @Column(columnDefinition = "TEXT")
    private String answer;

    @CreatedDate
    @Column(name = "create_dttm", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createDttm;

    @LastModifiedDate
    @Column(name = "update_dttm", columnDefinition = "DATETIME(6)")
    private LocalDateTime updateDttm;

    @CreatedBy
    @Column(name = "create_user_id", updatable = false)
    private Long createUserId;

    public static ReportAnswer of(Report report, TemplateQuestion question, String response, String answer) {
        ReportAnswer ra = new ReportAnswer();
        ra.report = report;
        ra.question = question;
        ra.response = response;
        ra.answer = answer;
        return ra;
    }

    public void updateAnswer(String response, String answer) {
        this.response = response;
        this.answer = answer;
    }
}
