package com.ctms.domain.report.entity;

import com.ctms.domain.template.entity.TemplateQuestionField;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * 리포트 답변 — 질문이 아니라 질문의 입력칸(field) 하나당 한 행.
 * 질문에 입력칸이 여러 개면 같은 질문에 대해 행이 여러 개 생김.
 */
@Entity
@Table(name = "report_answer",
        uniqueConstraints = @UniqueConstraint(name = "uk_answer_report_field",
                columnNames = {"report_id", "field_id"}))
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
    @JoinColumn(name = "field_id", nullable = false)
    private TemplateQuestionField field;

    /** 입력값. MULTI_SELECT는 JSON 배열 문자열 (e.g. ["Y","N/A"]) */
    @Column(name = "value", columnDefinition = "TEXT")
    private String value;

    @CreatedDate
    @Column(name = "create_dttm", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createDttm;

    @LastModifiedDate
    @Column(name = "update_dttm", columnDefinition = "DATETIME(6)")
    private LocalDateTime updateDttm;

    @CreatedBy
    @Column(name = "create_user_id", updatable = false)
    private Long createUserId;

    public static ReportAnswer of(Report report, TemplateQuestionField field, String value) {
        ReportAnswer ra = new ReportAnswer();
        ra.report = report;
        ra.field = field;
        ra.value = value;
        return ra;
    }

    public void updateValue(String value) {
        this.value = value;
    }
}
