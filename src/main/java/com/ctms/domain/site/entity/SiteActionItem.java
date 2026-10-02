package com.ctms.domain.site.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.study.entity.Study;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * 사이트 조치 항목 트래커.
 *
 * 리포트와 독립적으로 기록함 — 방문 중에 확인한 것을 먼저 기록하는용. 리포트에서도 불러올수 있음
 * 리포트에 실을 때는 참조가 아니라 {@code report_action_item} 으로 복사됨.
 */
@Entity
@Table(name = "site_action_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SiteActionItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @Column(name = "identified_date")
    private LocalDate identifiedDate;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    /** 중간 경과 또는 최종 처리 내용 */
    @Column(columnDefinition = "TEXT")
    private String resolution;

    @Column(name = "assigned_to", length = 200)
    private String assignedTo;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "resolved_date")
    private LocalDate resolvedDate;

    public static SiteActionItem of(Study study, Site site, LocalDate identifiedDate,
                                    String description, String resolution, String assignedTo,
                                    String status, LocalDate resolvedDate) {
        SiteActionItem item = new SiteActionItem();
        item.study = study;
        item.site = site;
        item.update(identifiedDate, description, resolution, assignedTo, status, resolvedDate);
        return item;
    }

    public void update(LocalDate identifiedDate, String description, String resolution,
                       String assignedTo, String status, LocalDate resolvedDate) {
        this.identifiedDate = identifiedDate;
        this.description = description;
        this.resolution = resolution;
        this.assignedTo = assignedTo;
        this.status = status != null && !status.isBlank() ? status : "OPEN";
        // 미해결로 되돌리면 해결일도 함께 지움 — 둘이 어긋나지 않게
        this.resolvedDate = "RESOLVED".equalsIgnoreCase(this.status) ? resolvedDate : null;
    }
}
