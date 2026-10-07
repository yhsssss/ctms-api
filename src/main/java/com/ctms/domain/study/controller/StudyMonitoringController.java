package com.ctms.domain.study.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.site.entity.SiteActionItem;
import com.ctms.domain.study.service.StudyMonitoringService;
import com.ctms.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/studies/{studyId}")
@RequiredArgsConstructor
public class StudyMonitoringController {

    private final StudyMonitoringService service;

    @GetMapping("/monitoring")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<List<SiteRow>> monitoring(@PathVariable Long studyId,
                                                 @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(service.monitoring(studyId, principal.getId()).stream()
                .map(SiteRow::from).toList());
    }

    @GetMapping("/action-items")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<List<StudyActionItemResponse>> actionItems(
            @PathVariable Long studyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(service.actionItems(studyId, principal.getId()).stream()
                .map(StudyActionItemResponse::from).toList());
    }

    // --- Records ---

    public record ReportRow(Long id, String reportType, Integer versionNo, String status,
                            String visitDate, String submittedAt, String approvedAt,
                            long revisionCount) {
        static ReportRow from(StudyMonitoringService.ReportBrief b) {
            return new ReportRow(b.id(), b.reportType(), b.versionNo(), b.status(),
                    b.visitDate() != null ? b.visitDate().toString() : null,
                    b.submittedAt() != null ? b.submittedAt().toString() : null,
                    b.approvedAt() != null ? b.approvedAt().toString() : null,
                    b.revisionCount());
        }
    }

    public record SiteRow(Long siteId, String siteNo, String siteName, String stage,
                          Long assignedCraId, String assignedCraName,
                          long openActionItems, List<ReportRow> reports) {
        static SiteRow from(StudyMonitoringService.SiteMonitoring m) {
            return new SiteRow(m.siteId(), m.siteNo(), m.siteName(), m.stage(),
                    m.assignedCraId(), m.assignedCraName(), m.openActionItems(),
                    m.reports().stream().map(ReportRow::from).toList());
        }
    }

    public record StudyActionItemResponse(Long id, Long siteId, String siteNo, String siteName,
                                          String identifiedDate, String description,
                                          String resolution, String assignedTo,
                                          String status, String resolvedDate) {
        static StudyActionItemResponse from(StudyMonitoringService.StudyActionItem row) {
            SiteActionItem i = row.item();
            return new StudyActionItemResponse(
                    i.getId(), i.getSite().getId(), row.siteNo(),
                    i.getSite().getSiteName(),
                    i.getIdentifiedDate() != null ? i.getIdentifiedDate().toString() : null,
                    i.getDescription(), i.getResolution(), i.getAssignedTo(),
                    i.getStatus(),
                    i.getResolvedDate() != null ? i.getResolvedDate().toString() : null);
        }
    }
}
