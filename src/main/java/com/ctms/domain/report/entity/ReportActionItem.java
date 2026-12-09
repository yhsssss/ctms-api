package com.ctms.domain.report.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.site.entity.SiteActionItem;
import com.ctms.domain.template.entity.TemplateQuestion;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "report_action_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportActionItem extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @Column(name = "identified_date")
    private LocalDate identifiedDate;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** 중간 경과 또는 최종 처리 내용 */
    @Column(name = "interim_description", columnDefinition = "TEXT")
    private String interimDescription;

    /** Site / Sponsor 등 */
    @Column(name = "assigned_to", length = 200)
    private String assignedTo;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "resolved_date")
    private LocalDate resolvedDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_item_id")
    private SiteActionItem sourceItem;

    /** 질문의 Action item 체크로 만든 것. 직접 추가·트래커에서 가져온 항목은 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id")
    private TemplateQuestion question;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    public static ReportActionItem of(Report report, LocalDate identifiedDate, String description,
                                      String interimDescription, String assignedTo,
                                      String status, LocalDate resolvedDate, int orderIndex,
                                      SiteActionItem sourceItem, TemplateQuestion question) {
        ReportActionItem item = new ReportActionItem();
        item.report = report;
        item.sourceItem = sourceItem;
        item.question = question;
        item.identifiedDate = identifiedDate;
        item.description = description;
        item.interimDescription = interimDescription;
        item.assignedTo = assignedTo;
        item.status = status != null && !status.isBlank() ? status : "OPEN";
        // 트래커와 같은 규칙 — 미해결이면 해결일 없음
        item.resolvedDate = "RESOLVED".equalsIgnoreCase(item.status) ? resolvedDate : null;
        item.orderIndex = orderIndex;
        return item;
    }

    /**
     * 리포트에 보이는 상태
     * 저장은 Open | Resolved 두 가지
     * Status : Open | Resolved | New
     * Open && 앞선 리포트에 이미 실린 항목은 Ongoing
     * 처음 실린 항목은 New
     * firstReportId: 이 항목의 트래커 원본이 처음 실린 리포트 (원본이 없으면 null)
     */
    public static String displayStatus(String status, Long firstReportId, Long reportId) {
        if ("RESOLVED".equalsIgnoreCase(status)) return "Resolved";
        return firstReportId != null && firstReportId < reportId ? "Ongoing" : "New";
    }
}
