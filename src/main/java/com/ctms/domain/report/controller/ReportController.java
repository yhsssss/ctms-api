package com.ctms.domain.report.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.report.dto.ReportSummaryDto;
import com.ctms.domain.report.entity.*;
import com.ctms.domain.report.service.ReportService;
import com.ctms.domain.report.service.ReviewService;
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
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final ReviewService reviewService;

    @GetMapping
    public ApiResponse<List<ReportSummaryDto>> search(
            @RequestParam(required = false) Long studyId,
            @RequestParam(required = false) Long siteId,
            @RequestParam(required = false) String reportType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long craId) {
        return ApiResponse.ok(reportService.search(studyId, siteId, reportType, status, craId));
    }

    @PostMapping
    @PreAuthorize("hasRole('CRA')")
    public ApiResponse<ReportResponse> createDraft(@Valid @RequestBody CreateReportRequest req,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        Report report = reportService.createDraft(req.studyId(), req.siteId(), req.reportType(),
                req.visitType(), principal.getId());
        return ApiResponse.ok(ReportResponse.from(report));
    }

    @PutMapping("/{reportId}/draft")
    @PreAuthorize("hasRole('CRA')")
    public ApiResponse<ReportResponse> saveDraft(@PathVariable Long reportId,
                                                 @Valid @RequestBody SaveDraftRequest req) {
        Report report = reportService.saveDraft(reportId, req.visitDate(), req.visitType(),
                req.purpose(), req.nextVisitDate(), req.coMonitorId(), req.answers(),
                req.attendees().stream().map(a -> new ReportService.AttendeeInput(
                        a.organization(), a.name(), a.title())).toList());
        return ApiResponse.ok(ReportResponse.from(report));
    }

    @PostMapping("/{reportId}/submit")
    @PreAuthorize("hasRole('CRA')")
    public ApiResponse<Void> submit(@PathVariable Long reportId) {
        reportService.submit(reportId);
        return ApiResponse.ok();
    }

    @PostMapping(value = "/{reportId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CRA')")
    public ApiResponse<Void> uploadAttachment(@PathVariable Long reportId,
                                              @RequestParam MultipartFile file,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        reportService.uploadAttachment(reportId, file, principal.getId());
        return ApiResponse.ok();
    }

    // --- PM Review ---

    @GetMapping("/pending")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<List<ReportSummaryDto>> getPending() {
        return ApiResponse.ok(reportService.search(null, null, null, "SUBMITTED", null));
    }

    @PostMapping("/{reportId}/review/comment")
    @PreAuthorize("hasRole('PM')")
    public ApiResponse<Void> comment(@PathVariable Long reportId,
                                     @RequestBody ReviewRequest req,
                                     @AuthenticationPrincipal UserPrincipal principal) {
        reviewService.addComment(reportId, principal.getId(), req.comment());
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
    public record CreateReportRequest(
            @NotNull Long studyId, @NotNull Long siteId,
            @NotBlank String reportType, @NotNull VisitType visitType) {}

    public record SaveDraftRequest(
            LocalDate visitDate, VisitType visitType, String purpose,
            LocalDate nextVisitDate, Long coMonitorId,
            Map<Long, String> answers, List<AttendeeInput> attendees) {
        public record AttendeeInput(String organization, String name, String title) {}
    }

    public record ReviewRequest(String comment) {}

    public record ReportResponse(Long id, Long studyId, Long siteId, String reportType,
                                 Integer versionNo, String status) {
        static ReportResponse from(Report r) {
            return new ReportResponse(r.getId(), r.getStudy().getId(), r.getSite().getId(),
                    r.getReportType(), r.getVersionNo(), r.getStatus().name());
        }
    }
}
