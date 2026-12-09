package com.ctms.domain.report.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.report.dto.ReportSummaryDto;
import com.ctms.domain.report.entity.*;
import com.ctms.domain.report.service.ReportHistoryService;
import com.ctms.domain.report.service.ReportService;
import com.ctms.domain.report.service.ReportCommentService;
import com.ctms.domain.report.service.ReviewService;
import com.ctms.domain.report.entity.ReportComment;
import com.ctms.infrastructure.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final ReviewService reviewService;
    private final ReportHistoryService historyService;
    private final ReportCommentService commentService;

    @GetMapping
    public ApiResponse<List<ReportSummaryDto>> search(
            @RequestParam(required = false) Long studyId,
            @RequestParam(required = false) Long siteId,
            @RequestParam(required = false) String reportType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long craId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(
                reportService.searchWithIpmv(studyId, siteId, reportType, status, craId, principal.getId()));
    }

    /**
     * IP Monitoring Reports — 스터디 IP Monitor 와 그 스터디 PM(초안 제외), IP 담당자만
     * 승인본은 Final Reports 에서 모두 열람
     */
    @GetMapping("/ipmv")
    @PreAuthorize("hasAnyRole('PM', 'CRA', 'ADMIN', 'DM')")
    public ApiResponse<List<ReportSummaryDto>> searchIpmv(
            @RequestParam(required = false) Long studyId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reportService.searchIpmv(studyId, status, principal.getId()));
    }

    /** Final Reports — 승인된 리포트는 담당이 아니어도 모두 열람 */
    @GetMapping("/final")
    @PreAuthorize("hasAnyRole('PM', 'CRA', 'ADMIN')")
    public ApiResponse<List<ReportSummaryDto>> searchFinal(
            @RequestParam(required = false) Long studyId,
            @RequestParam(required = false) Long siteId,
            @RequestParam(required = false) String reportType) {
        return ApiResponse.ok(reportService.searchFinal(studyId, siteId, reportType));
    }

    /** Create New Report */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<ReportResponse> createDraft(@Valid @RequestBody CreateReportRequest req,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        Report report = reportService.createDraft(req.studyId(), req.siteId(), req.reportType(),
                req.visitType(), principal.getId());
        return ApiResponse.ok(ReportResponse.from(report));
    }

    @GetMapping("/{reportId}")
    @PreAuthorize("hasAnyRole('PM', 'CRA', 'ADMIN')")
    public ApiResponse<ReportDetailResponse> getDetail(@PathVariable Long reportId,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        ReportService.ReportDetailData data = reportService.getDetailData(reportId, principal.getId());
        return ApiResponse.ok(ReportDetailResponse.from(
                data.report(), data.piName(), data.siteNo(), data.answers(), data.attendees(), data.actionItems(),
                data.firstReportIds(), data.reviewAccess(), data.reviewerName(), data.pdId(), data.pdName(), data.permissions()));
    }

    @PutMapping("/{reportId}/draft")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<ReportResponse> saveDraft(@PathVariable Long reportId,
                                                 @Valid @RequestBody SaveDraftRequest req,
                                                 @AuthenticationPrincipal UserPrincipal principal) {
        Report report = reportService.saveDraft(reportId, req.visitDate(), req.visitEndDate(),
                req.visitType(),
                req.visitLocation(), req.additionalComments(), req.coMonitorId(),
                req.answers() != null ? req.answers().stream()
                        .map(a -> new ReportService.AnswerInput(a.fieldId(), a.value()))
                        .toList() : List.of(),
                req.attendees() != null ? req.attendees().stream()
                        .map(a -> new ReportService.AttendeeInput(a.organization(), a.name(), a.title(), a.remote()))
                        .toList() : List.of(),
                req.actionItems() != null ? req.actionItems().stream()
                        .map(i -> new ReportService.ActionItemInput(i.sourceItemId(),
                                i.identifiedDate(), i.description(),
                                i.interimDescription(), i.assignedTo(), i.status(), i.resolvedDate(),
                                i.questionId()))
                        .toList() : List.of(),
                req.changeReason(), req.editVersion(), principal.getId());
        return ApiResponse.ok(ReportResponse.from(report));
    }

    /** 제출 취소 — 리뷰 시작 전에 작성자가 되돌려 다시 편집 가능한 상태로 전환 */
    @PostMapping("/{reportId}/withdraw")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<Void> withdraw(@PathVariable Long reportId,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        reportService.withdraw(reportId, principal.getId());
        return ApiResponse.ok();
    }

    /** 마지막 제출본 — 화면에서 현재 상태와 비교해 변경된 칸을 표시 (contents changes) */
    @GetMapping("/{reportId}/snapshot")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<SnapshotResponse> getSnapshot(@PathVariable Long reportId,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reportService.getLatestSnapshot(reportId, principal.getId())
                .map(SnapshotResponse::from)
                .orElse(null));
    }

    @DeleteMapping("/{reportId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<Void> delete(@PathVariable Long reportId,
                                   @AuthenticationPrincipal UserPrincipal principal) {
        reportService.delete(reportId, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{reportId}/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<Void> submit(@PathVariable Long reportId,
                                   @AuthenticationPrincipal UserPrincipal principal) {
        reportService.submit(reportId, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping(value = "/{reportId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<Void> uploadAttachment(@PathVariable Long reportId,
                                              @RequestParam MultipartFile file,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        reportService.uploadAttachment(reportId, file, principal.getId());
        return ApiResponse.ok();
    }

    /** 감사 추적 — 생성/제출/리뷰/재수정요청/재제출/승인 전체 이력 */
    @GetMapping("/{reportId}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<HistoryResponse>> getHistory(@PathVariable Long reportId,
                                                         @AuthenticationPrincipal UserPrincipal principal) {
        reportService.requireReviewAccess(reportId, principal.getId());
        return ApiResponse.ok(historyService.getHistory(reportId).stream()
                .map(HistoryResponse::from).toList());
    }

    // --- PM Review ---

    @GetMapping("/pending")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<List<ReportSummaryDto>> getPending(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(
                reportService.search(null, null, null, "SUBMITTED", null, principal.getId()));
    }

    /** Start Review — PM이 리뷰 시작. 이후 CRA는 제출을 취소 불가 */
    @PostMapping("/{reportId}/review/start")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<Void> startReview(@PathVariable Long reportId,
                                         @AuthenticationPrincipal UserPrincipal principal) {
        reviewService.startReview(reportId, principal.getId());
        return ApiResponse.ok();
    }

    /** 같은 스터디의 다른 PM/PA 가 리뷰 담당을 가져옴 */
    @PostMapping("/{reportId}/review/take-over")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<Void> takeOverReview(@PathVariable Long reportId,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        reviewService.takeOverReview(reportId, principal.getId());
        return ApiResponse.ok();
    }

    /** Send to PD — 담당 PM 이 PM/PA 리뷰를 마치고 스터디 PD 에게 넘김. PM 은 직접 승인 불가 */
    @PostMapping("/{reportId}/review/send-to-pd")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<Void> sendToPd(@PathVariable Long reportId,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        reviewService.sendToPd(reportId, principal.getId());
        return ApiResponse.ok();
    }

    @GetMapping("/{reportId}/comments")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA', 'DM')")
    public ApiResponse<List<CommentResponse>> getComments(@PathVariable Long reportId,
                                                          @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(commentService.list(reportId, principal.getId()).stream()
                .map(c -> CommentResponse.from(c, principal.getId())).toList());
    }

    @PostMapping("/{reportId}/comments")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA', 'DM')")
    public ApiResponse<CommentResponse> addComment(@PathVariable Long reportId,
                                                   @RequestBody CommentRequest req,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(CommentResponse.from(
                commentService.add(reportId, principal.getId(), req.content()), principal.getId()));
    }

    @DeleteMapping("/comments/{commentId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA', 'DM')")
    public ApiResponse<Void> deleteComment(@PathVariable Long commentId,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        commentService.delete(commentId, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{reportId}/review/approve")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<Void> approve(@PathVariable Long reportId,
                                     @AuthenticationPrincipal UserPrincipal principal) {
        reviewService.approve(reportId, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{reportId}/review/revision")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<Void> requestRevision(@PathVariable Long reportId,
                                             @RequestBody ReviewRequest req,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        reviewService.requestRevision(reportId, principal.getId(), req.comment());
        return ApiResponse.ok();
    }

    /** PDF Preview — Approved 전이면 워터마크가 추가, 브라우저에서 바로 열도록 inline 으로 내려줌 */
    @GetMapping("/{reportId}/pdf/preview")
    @PreAuthorize("hasAnyRole('PM', 'CRA', 'ADMIN')")
    public ResponseEntity<byte[]> previewPdf(@PathVariable Long reportId,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        byte[] pdf = reviewService.generatePreviewPdf(reportId, principal.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"preview-" + reportId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/{reportId}/pdf")
    @PreAuthorize("hasAnyRole('PM', 'CRA', 'ADMIN')")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable Long reportId,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        byte[] pdf = reviewService.generatePdf(reportId, principal.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report-" + reportId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    // --- Records ---
    /** siteId 는 IPMV(스터디 단위, 사이트 없음)일 때만 비움 */
    public record CreateReportRequest(
            @NotNull Long studyId, Long siteId,
            @NotBlank String reportType, @NotNull VisitType visitType) {}

    public record SaveDraftRequest(
            LocalDate visitDate, LocalDate visitEndDate,
            VisitType visitType, String visitLocation, String additionalComments, Long coMonitorId,
            List<AnswerInput> answers, List<AttendeeInput> attendees,
            List<ActionItemInput> actionItems,
            /** 리뷰 중(IN_REVIEW / PD_REVIEW)인 리포트를 고칠 때만 필수 */
            String changeReason,
            /** 화면이 불러온 상세의 editVersion — 그 사이 다른 사람이 저장했으면 409 */
            Integer editVersion) {
        /** fieldId는 템플릿 조회 응답의 question.fields[].id */
        public record AnswerInput(Long fieldId, String value) {}
        /** remote 를 빼고 보내면 false — On-site 방문에 원격으로 들어온 사람만 true */
        public record AttendeeInput(String organization, String name, String title, boolean remote) {}
        /** 트래커에서 가져온 사본이면 sourceItemId 를 그대로 돌려보내야 중복 등록이 안 됨. questionId 는 질문에서 체크해 만든 항목 */
        public record ActionItemInput(Long sourceItemId, LocalDate identifiedDate, String description,
                                      String interimDescription, String assignedTo,
                                      String status, LocalDate resolvedDate, Long questionId) {}
    }

    /** payload는 제출 시점의 헤더/답변/참석자를 담은 JSON 문자열 그대로 내려준다 */
    public record SnapshotResponse(int seq, String payload, LocalDateTime createDttm) {
        static SnapshotResponse from(ReportSnapshot s) {
            return new SnapshotResponse(s.getSeq(), s.getPayload(), s.getCreateDttm());
        }
    }

    public record CommentRequest(String content) {}

    /** canDelete 는 본인 글인지로 정해지고, ADMIN 은 서버가 따로 허용한다 */
    public record CommentResponse(Long id, String authorName, Long authorId,
                                  String content, LocalDateTime createDttm, boolean canDelete) {
        static CommentResponse from(ReportComment c, Long viewerId) {
            return new CommentResponse(c.getId(), c.getAuthor().getName(), c.getAuthor().getId(),
                    c.getContent(), c.getCreateDttm(), c.getAuthor().getId().equals(viewerId));
        }
    }

    public record HistoryResponse(Long id, String action, String actorName,
                                  String fromStatus, String toStatus,
                                  String commentText, LocalDateTime createDttm) {
        static HistoryResponse from(ReportHistory h) {
            return new HistoryResponse(
                    h.getId(),
                    h.getAction().name(),
                    h.getActor().getName(),
                    h.getFromStatus() != null ? h.getFromStatus().name() : null,
                    h.getToStatus() != null ? h.getToStatus().name() : null,
                    h.getCommentText(),
                    h.getCreateDttm());
        }
    }

    public record ReviewRequest(String comment) {}

    public record ReportResponse(Long id, Long studyId, Long siteId, String reportType,
                                 Integer versionNo, String status) {
        static ReportResponse from(Report r) {
            return new ReportResponse(r.getId(), r.getStudy().getId(),
                    r.getSite() != null ? r.getSite().getId() : null,
                    r.getReportType(), r.getVersionNo(), r.getStatus().name());
        }
    }

    public record ReportDetailResponse(
            // ── Core ──────────────────────────────────────────────────────
            Long id, Long studyId, String studyTitle, Long siteId, String siteName,
            String reportType, Long templateId, Integer versionNo, String status,
            // ── Study Information (header) ─────────────────────────────
            String client, String protocolNo, String projectCd,
            String drug, String indication, String studyPopulation,
            // ── Investigator Information (header) ──────────────────────
            String piName, String siteNo, String siteAddress,
            // ── Trip Information ───────────────────────────────────────
            String visitType, String visitDate, String visitEndDate, String visitLocation,
            String monitorName, Long coMonitorId, String coMonitorName,
            String additionalComments,
            List<AnswerDto> answers, List<AttendeeDto> attendees,
            List<ActionItemDto> actionItems,
            /** false 면 승인본만 열람 — 코멘트·이력·제출본 비교를 화면에서 숨김 */
            boolean reviewAccess,
            // ── Review ─────────────────────────────────────────────────
            /** PM/PA 리뷰 담당. 아직 아무도 맡지 않았으면 null */
            Long reviewerId, String reviewerName,
            /** 스터디 PD. 지정 전이면 null */
            Long pdId, String pdName,
            /** 저장할 때 그대로 돌려보내야 함 (동시 수정 확인) */
            int editVersion,
            /** 이 사용자에게 보일 버튼 — 서버가 계산 */
            ReportService.ReportPermissions permissions) {

        /** questionId는 프론트에서 질문 단위로 묶기 위한 것 — 저장 키는 fieldId임 */
        public record AnswerDto(Long questionId, Long fieldId, String fieldLabel, String value) {}
        public record AttendeeDto(String organization, String name, String title, boolean remote) {}
        /**
         * status 는 저장값(OPEN / RESOLVED). firstReportId 는 트래커 원본이 처음 실린 리포트 —
         * 이 리포트보다 앞이면 Ongoing, 아니면 New 로 표시 (트래커 원본이 없으면 null = New)
         */
        public record ActionItemDto(Long sourceItemId, String identifiedDate, String description,
                                    String interimDescription, String assignedTo,
                                    String status, String resolvedDate, Long firstReportId, Long questionId) {}

        static ReportDetailResponse from(Report r, String piName, String siteNo, List<ReportAnswer> answers,
                                         List<ReportAttendee> attendees,
                                         List<ReportActionItem> actionItems, Map<Long, Long> firstReportIds,
                                         boolean reviewAccess,
                                         String reviewerName, Long pdId, String pdName,
                                         ReportService.ReportPermissions permissions) {
            return new ReportDetailResponse(
                    // Core
                    r.getId(),
                    r.getStudy().getId(),
                    r.getStudy().getTitle(),
                    // IPMV 는 사이트가 없음 — 장소는 visitLocation
                    r.getSite() != null ? r.getSite().getId() : null,
                    r.getSite() != null ? r.getSite().getSiteName() : null,
                    r.getReportType(),
                    r.getTemplate() != null ? r.getTemplate().getId() : null,
                    r.getVersionNo(),
                    r.getStatus().name(),
                    // Study Information
                    r.getStudy().getSponsor(),
                    r.getStudy().getProtocolNo(),
                    r.getStudy().getProjectCd(),
                    r.getStudy().getDrug(),
                    r.getStudy().getIndication(),
                    r.getStudy().getStudyPopulation(),
                    // Investigator Information
                    piName,
                    siteNo,
                    r.getSite() != null ? r.getSite().getSiteAddress() : null,
                    // Trip Information
                    r.getVisitType() != null ? r.getVisitType().name() : null,
                    r.getVisitDate() != null ? r.getVisitDate().toString() : null,
                    r.getVisitEndDate() != null ? r.getVisitEndDate().toString() : null,
                    r.getVisitLocation(),
                    r.getCra().getName(),
                    r.getCoMonitor() != null ? r.getCoMonitor().getId() : null,
                    r.getCoMonitor() != null ? r.getCoMonitor().getName() : null,
                    r.getAdditionalComments(),
                    answers.stream().map(a -> new AnswerDto(
                            a.getField().getQuestion().getId(), a.getField().getId(),
                            a.getField().getFieldLabel(), a.getValue())).toList(),
                    attendees.stream().map(a -> new AttendeeDto(
                            a.getOrganization(), a.getName(), a.getTitle(), a.isRemote())).toList(),
                    actionItems.stream().map(i -> new ActionItemDto(
                            i.getSourceItem() != null ? i.getSourceItem().getId() : null,
                            i.getIdentifiedDate() != null ? i.getIdentifiedDate().toString() : null,
                            i.getDescription(), i.getInterimDescription(), i.getAssignedTo(),
                            i.getStatus(),
                            i.getResolvedDate() != null ? i.getResolvedDate().toString() : null,
                            i.getSourceItem() != null ? firstReportIds.get(i.getSourceItem().getId()) : null,
                            i.getQuestion() != null ? i.getQuestion().getId() : null))
                            .toList(),
                    reviewAccess,
                    r.getReviewer() != null ? r.getReviewer().getId() : null, reviewerName,
                    pdId, pdName,
                    r.getEditVersion(),
                    permissions
            );
        }
    }
}
