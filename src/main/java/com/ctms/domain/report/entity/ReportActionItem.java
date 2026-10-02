package com.ctms.domain.report.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.site.entity.SiteActionItem;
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

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    public static ReportActionItem of(Report report, LocalDate identifiedDate, String description,
                                      String interimDescription, String assignedTo,
                                      String status, LocalDate resolvedDate, int orderIndex,
                                      SiteActionItem sourceItem) {
        ReportActionItem item = new ReportActionItem();
        item.report = report;
        item.sourceItem = sourceItem;
        item.identifiedDate = identifiedDate;
        item.description = description;
        item.interimDescription = interimDescription;
        item.assignedTo = assignedTo;
        item.status = status != null && !status.isBlank() ? status : "OPEN";
        item.resolvedDate = resolvedDate;
        item.orderIndex = orderIndex;
        return item;
    }
}
