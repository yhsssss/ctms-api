package com.ctms.domain.report.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.entity.*;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.report.repository.ReportHistoryRepository;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.pdf.PdfGenerator;
import com.ctms.infrastructure.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Base64;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReportRepository reportRepository;
    private final ReportHistoryService historyService;
    private final UserRepository userRepository;
    private final PdfGenerator pdfGenerator;
    private final StorageService storageService;

    /** 코멘트를 남기며 리뷰 시작 (SUBMITTED → IN_REVIEW) */
    @Transactional
    public void addComment(Long reportId, Long pmId, String comment) {
        Report report = getReport(reportId);
        ReportStatus fromStatus = report.getStatus();
        report.startReview();
        historyService.record(report, pmId, ReportAction.COMMENTED,
                fromStatus, report.getStatus(), comment);
    }

    @Transactional
    public void approve(Long reportId, Long pmId) {
        Report report = getReport(reportId);
        User pm = userRepository.findById(pmId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        ReportStatus fromStatus = report.getStatus();
        report.approve(pm);
        historyService.record(report, pmId, ReportAction.APPROVED,
                fromStatus, report.getStatus(), null);
    }

    @Transactional
    public void requestRevision(Long reportId, Long pmId, String comment) {
        Report report = getReport(reportId);
        ReportStatus fromStatus = report.getStatus();
        report.requestRevision();
        historyService.record(report, pmId, ReportAction.REVISION_REQUESTED,
                fromStatus, report.getStatus(), comment);
    }

    @Transactional(readOnly = true)
    public List<Report> getPendingReports() {
        return reportRepository.findByStatusOrderByCreateDttmDesc(ReportStatus.SUBMITTED);
    }



    @Transactional(readOnly = true)
    public byte[] generatePdf(Long reportId, Long pmId) {
        Report report = getReport(reportId);
        if (report.getStatus() != ReportStatus.APPROVED) {
            throw new BusinessException(ErrorCode.REPORT_NOT_APPROVED);
        }

        User pm = userRepository.findById(pmId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        String sigBase64 = buildSignatureBase64(pm);
        String html = buildReportHtml(report, sigBase64);
        return pdfGenerator.generateFromHtml(html);
    }

    private Report getReport(Long reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
    }

    private String buildSignatureBase64(User pm) {
        if (pm.getSigImagePath() == null) return "";
        byte[] bytes = storageService.load(pm.getSigImagePath());
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private String buildReportHtml(Report report, String sigBase64) {
        var study = report.getStudy();
        var site = report.getSite();
        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8">
            <style>
              body { font-family: Arial, sans-serif; font-size: 12px; margin: 0; }
              h1 { text-align: center; font-size: 18px; }
              h2 { font-size: 14px; border-bottom: 1px solid #ccc; padding-bottom: 4px; }
              table { width: 100%%; border-collapse: collapse; margin-bottom: 12px; }
              td { padding: 4px 8px; border: 1px solid #ddd; }
              .label { background: #f5f5f5; width: 30%%; font-weight: bold; }
              .sig { margin-top: 20px; }
              .sig img { max-height: 60px; }
            </style>
            </head>
            <body>
            <h1>Clinical Visit Report</h1>

            <h2>Study Information</h2>
            <table>
              <tr><td class="label">Sponsor</td><td>%s</td></tr>
              <tr><td class="label">Project Code</td><td>%s</td></tr>
              <tr><td class="label">Drug</td><td>%s</td></tr>
              <tr><td class="label">Protocol No.</td><td>%s</td></tr>
              <tr><td class="label">Study Population</td><td>%s</td></tr>
            </table>

            <h2>Investigator Information</h2>
            <table>
              <tr><td class="label">PI Name</td><td>%s</td></tr>
              <tr><td class="label">Site Address</td><td>%s</td></tr>
            </table>

            <h2>Trip Information</h2>
            <table>
              <tr><td class="label">Visit Date</td><td>%s</td></tr>
              <tr><td class="label">Visit Type</td><td>%s</td></tr>
              <tr><td class="label">Purpose</td><td>%s</td></tr>
            </table>

            <div class="sig">
              <p><strong>Approved by PM</strong> — %s</p>
              %s
            </div>
            </body>
            </html>
            """.formatted(
                study.getSponsor(), study.getProjectCd(), study.getDrug(),
                study.getProtocolNo(), study.getStudyPopulation(),
                site.getPiName(), site.getSiteAddress(),
                formatVisitDate(report), report.getVisitType(), report.getPurpose(),
                report.getApprovedAt(),
                sigBase64.isEmpty() ? "" : "<img src=\"" + sigBase64 + "\" />"
        );
    }

    /** 방문일 표기 — 종료일이 있으면 기간으로 */
    private String formatVisitDate(Report report) {
        if (report.getVisitDate() == null) return "";
        return report.getVisitEndDate() == null
                ? report.getVisitDate().toString()
                : report.getVisitDate() + " ~ " + report.getVisitEndDate();
    }

}
