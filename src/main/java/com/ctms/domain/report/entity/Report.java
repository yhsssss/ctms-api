package com.ctms.domain.report.entity;

import com.ctms.common.BaseEntity;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.template.entity.ReportTemplate;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "report",
        uniqueConstraints = @UniqueConstraint(name = "uk_report_version",
                columnNames = {"site_id", "study_id", "report_type", "version_no"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Report extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    /** IPMV 는 사이트가 아니라 약국 방문이라 null — 장소는 visitLocation 에 직접 입력 */
    @JoinColumn(name = "site_id")
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cra_id", nullable = false)
    private User cra;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "co_monitor_id")
    private User coMonitor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private User approvedBy;

    /**
     * PM/PA 리뷰 담당 — Start review 를 누른 사람(Take over 로 바뀜).
     * Send back 뒤 재제출돼도 그대로 둬서 같은 사람에게 돌아가게 함
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    /**
     * 저장할 때마다 1씩 오름. 화면이 불러온 값과 다르면 그 사이 다른 사람이 저장한 것이라 거부함
     * (리뷰어 둘이 같은 리포트를 고칠 때 뒤에 저장한 쪽이 앞사람 수정을 덮어쓰지 않도록)
     */
    @Builder.Default
    @Column(name = "edit_version", nullable = false)
    private int editVersion = 0;

    @Column(name = "report_type", nullable = false, length = 10)
    private String reportType;

    /**
     * 작성 시점의 템플릿 버전을 고정
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private ReportTemplate template;

    @Builder.Default
    @Column(name = "version_no", nullable = false)
    private Integer versionNo = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "visit_type", nullable = false, length = 20)
    private VisitType visitType;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReportStatus status = ReportStatus.DRAFT;

    @Column(name = "visit_date")
    private LocalDate visitDate;

    /** 방문 종료일 - NULL이면 단일 날짜 방문 */
    @Column(name = "visit_end_date")
    private LocalDate visitEndDate;

    @Column(name = "visit_location", length = 500)
    private String visitLocation;

    @Column(name = "additional_comments", columnDefinition = "TEXT")
    private String additionalComments;

    @Column(name = "submitted_at", columnDefinition = "DATETIME(6)")
    private LocalDateTime submittedAt;

    @Column(name = "approved_at", columnDefinition = "DATETIME(6)")
    private LocalDateTime approvedAt;

    public void submit() {
        requireStatus(ReportStatus.DRAFT);
        this.status = ReportStatus.SUBMITTED;
        this.submittedAt = LocalDateTime.now();
    }

    public void startReview(User reviewer) {
        requireStatus(ReportStatus.SUBMITTED);
        this.status = ReportStatus.IN_REVIEW;
        this.reviewer = reviewer;
    }

    /** 리뷰 담당을 바꿈 — 재제출을 기다리는 중(SUBMITTED)이거나 리뷰 중일 때 */
    public void takeOverReview(User reviewer) {
        if (this.status != ReportStatus.SUBMITTED && this.status != ReportStatus.IN_REVIEW) {
            throw new BusinessException(ErrorCode.REPORT_STATUS_INVALID);
        }
        this.reviewer = reviewer;
    }

    public void sendToPd() {
        requireStatus(ReportStatus.IN_REVIEW);
        this.status = ReportStatus.PD_REVIEW;
    }

    public void approve(User pd) {
        requireStatus(ReportStatus.PD_REVIEW);
        this.status = ReportStatus.APPROVED;
        this.approvedBy = pd;
        this.approvedAt = LocalDateTime.now();
    }

    /** PM 리뷰 중이든 PD 리뷰 중이든 CRA 에게 돌아감 */
    public void requestRevision() {
        if (this.status != ReportStatus.IN_REVIEW && this.status != ReportStatus.PD_REVIEW) {
            throw new BusinessException(ErrorCode.REPORT_STATUS_INVALID);
        }
        this.status = ReportStatus.REVISION_REQUESTED;
    }

    /**
     * 화면이 불러온 시점의 editVersion 과 맞을 때만 저장을 이어감.
     * null 이면 검사하지 않음 — 예전 화면이나 버전을 모르는 호출을 막지 않으려고
     */
    public void checkAndBumpEditVersion(Integer expected) {
        if (expected != null && expected != this.editVersion) {
            throw new BusinessException(ErrorCode.REPORT_EDIT_CONFLICT);
        }
        this.editVersion++;
    }


    /** 제출 취소 — 리뷰가 시작되기 전(SUBMITTED)에만 */
    public void withdraw() {
        requireStatus(ReportStatus.SUBMITTED);
        this.status = ReportStatus.DRAFT;
        // submittedAt 기록 유지 - Audit Trail
    }

    public void resubmit() {
        requireStatus(ReportStatus.REVISION_REQUESTED);
        this.status = ReportStatus.SUBMITTED;
        this.submittedAt = LocalDateTime.now();
    }

    /**
     * 승인된 리포트만 잠근다. <em>누가</em> 편집할 수 있는지는 상태에 따라 다르므로
     * (SUBMITTED / IN_REVIEW 는 PM·ADMIN 만)
     */
    public void updateDraft(LocalDate visitDate, LocalDate visitEndDate, VisitType visitType,
                            String visitLocation, String additionalComments, User coMonitor) {
        if (this.status == ReportStatus.APPROVED) {
            throw new BusinessException(ErrorCode.REPORT_STATUS_INVALID);
        }
        if (visitDate != null)     this.visitDate = visitDate;
        // 기간 → 단일 날짜로 되돌릴 수 있어야 하므로 null 을 '지우기'로 받는다
        this.visitEndDate = visitEndDate;
        if (visitType != null)     this.visitType = visitType;
        this.visitLocation = visitLocation;          // null = clear is intentional
        this.additionalComments = additionalComments; // null = clear is intentional
        this.coMonitor = coMonitor;
    }

    private void requireStatus(ReportStatus expected) {
        if (this.status != expected) {
            throw new BusinessException(ErrorCode.REPORT_STATUS_INVALID);
        }
    }
}
