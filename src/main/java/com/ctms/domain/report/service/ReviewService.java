package com.ctms.domain.report.service;

import com.ctms.common.RichText;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.entity.*;
import com.ctms.domain.report.entity.ReportAttendee;
import com.ctms.domain.report.entity.ReportActionItem;
import com.ctms.domain.report.repository.ReportActionItemRepository;
import com.ctms.domain.report.repository.ReportAnswerRepository;
import com.ctms.domain.report.repository.ReportAttendeeRepository;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.template.entity.AnswerType;
import com.ctms.domain.template.entity.ReportTemplate;
import com.ctms.domain.template.entity.TableColumn;
import com.ctms.domain.template.entity.TemplateQuestion;
import com.ctms.domain.template.entity.TemplateQuestionField;
import com.ctms.domain.template.entity.TemplateSection;
import com.ctms.domain.template.service.TemplateService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.domain.study.entity.StudySite;
import com.ctms.infrastructure.pdf.PdfGenerator;
import com.ctms.infrastructure.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    @Value("${pdf.logo-path:}")
    private String logoPath;
    @Value("${pdf.company-name:}")
    private String companyName;
    @Value("${pdf.company-address:}")
    private String companyAddress;
    @Value("${pdf.company-contact:}")
    private String companyContact;

    private final ReportRepository reportRepository;
    private final ReportHistoryService historyService;
    private final UserRepository userRepository;
    private final PdfGenerator pdfGenerator;
    private final StorageService storageService;
    private final ReportAnswerRepository answerRepository;
    private final ReportAttendeeRepository attendeeRepository;
    private final ReportActionItemRepository actionItemRepository;
    private final ObjectMapper objectMapper;
    private final ReportService reportService;
    private final TemplateService templateService;

    /** 문서 표기 — 14 DEC 2026 (월은 대문자) */
    private static final DateTimeFormatter DOC_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter APPROVED_AT = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.ENGLISH);

    // ── 리뷰 흐름: CRA → PM/PA(담당 1명) → PD(스터디당 1명) → 승인 ─────────────────────────────
    // 버튼 노출 규칙은 ReportService.permissionsFor 가 같은 판단을 함 — 한쪽을 바꾸면 같이 바꿀 것

    /**
     * 리뷰 착수 (SUBMITTED → IN_REVIEW). 누른 PM 이 리뷰 담당이 되고, 이 시점부터 CRA는 제출을 취소할 수 없다.
     * 재제출된 리포트는 이전 담당에게 돌아가 있으므로 다른 PM 은 Take over 로 가져와야 함
     */
    @Transactional
    public void startReview(Long reportId, Long pmId) {
        Report report = getReport(reportId);
        User pm = requireFirstStageReviewer(report, pmId);
        if (report.getReviewer() != null && !ReportService.isReviewer(report, pm)) {
            throw new BusinessException(ErrorCode.REVIEW_ASSIGNED_TO_OTHER);
        }
        ReportStatus fromStatus = report.getStatus();
        report.startReview(pm);
        historyService.record(report, pmId, ReportAction.REVIEW_STARTED,
                fromStatus, report.getStatus(), null);
    }

    /** 같은 스터디의 다른 PM/PA 가 리뷰 담당을 가져감 (담당자 부재 등). 이력에 누구에게서 가져왔는지 남김 */
    @Transactional
    public void takeOverReview(Long reportId, Long pmId) {
        Report report = getReport(reportId);
        User pm = requireFirstStageReviewer(report, pmId);
        if (report.getReviewer() == null) {
            // 아직 아무도 맡지 않았으면 가져올 게 없음 — Start review 로
            throw new BusinessException(ErrorCode.REPORT_STATUS_INVALID);
        }
        if (ReportService.isReviewer(report, pm)) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_YOURS);
        }
        String previous = report.getReviewer().getName();
        report.takeOverReview(pm);
        historyService.record(report, pmId, ReportAction.REVIEW_TAKEN_OVER,
                null, null, "Took over the review from " + previous);
    }

    /** 담당 PM 이 PD 에게 넘김 (IN_REVIEW → PD_REVIEW). PM 은 직접 승인할 수 없고 반드시 이 단계를 거침 */
    @Transactional
    public void sendToPd(Long reportId, Long pmId) {
        Report report = getReport(reportId);
        User pm = requireUser(pmId);
        if (!ReportService.isReviewer(report, pm)) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_ASSIGNED_TO_YOU);
        }
        if (reportService.studyPd(report).isEmpty()) {
            throw new BusinessException(ErrorCode.STUDY_PD_NOT_ASSIGNED);
        }
        ReportStatus fromStatus = report.getStatus();
        report.sendToPd();
        historyService.record(report, pmId, ReportAction.SENT_TO_PD,
                fromStatus, report.getStatus(), null);
    }

    /** PD 의 최종 승인 (PD_REVIEW → APPROVED) */
    @Transactional
    public void approve(Long reportId, Long pdId) {
        Report report = getReport(reportId);
        User pd = requireUser(pdId);
        if (!reportService.isStudyPd(report, pd)) {
            throw new BusinessException(ErrorCode.REVIEW_PD_ONLY);
        }
        ReportStatus fromStatus = report.getStatus();
        report.approve(pd);
        historyService.record(report, pdId, ReportAction.APPROVED,
                fromStatus, report.getStatus(), null);
    }

    /**
     * CRA 에게 돌려보냄 — PM 리뷰 중이면 담당 PM, PD 리뷰 중이면 PD 만.
     * 리뷰 담당은 그대로 남아 재제출되면 같은 PM 에게 돌아가고, PD 가 돌려보낸 것도 PM 리뷰부터 다시 거침
     */
    @Transactional
    public void requestRevision(Long reportId, Long pmId, String comment) {
        // 반려는 사유가 없으면 CRA가 무엇을 고쳐야 할지 알 수 없다
        if (comment == null || comment.isBlank()) {
            throw new BusinessException(ErrorCode.REVISION_COMMENT_REQUIRED);
        }
        Report report = getReport(reportId);
        User actor = requireUser(pmId);
        if (report.getStatus() == ReportStatus.PD_REVIEW) {
            if (!reportService.isStudyPd(report, actor)) throw new BusinessException(ErrorCode.REVIEW_PD_ONLY);
        } else if (!ReportService.isReviewer(report, actor)) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_ASSIGNED_TO_YOU);
        }
        ReportStatus fromStatus = report.getStatus();
        report.requestRevision();
        historyService.record(report, pmId, ReportAction.REVISION_REQUESTED,
                fromStatus, report.getStatus(), comment);
    }

    /** PM/PA 리뷰를 맡을 수 있는 사람 — 이 스터디의 PM 멤버이면서 PD 가 아닌 사람 */
    private User requireFirstStageReviewer(Report report, Long pmId) {
        User pm = requireUser(pmId);
        if (!reportService.isStudyPm(report, pm)) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_STUDY_PM);
        }
        if (reportService.isStudyPd(report, pm)) {
            throw new BusinessException(ErrorCode.REVIEW_PD_NOT_FIRST_REVIEWER);
        }
        return pm;
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }



    @Transactional(readOnly = true)
    /** 최종본 다운로드 — 승인된 리포트만 */
    public byte[] generatePdf(Long reportId, Long actorId) {
        Report report = getReport(reportId);
        reportService.requireReadAccess(reportId, actorId);
        if (report.getStatus() != ReportStatus.APPROVED) {
            throw new BusinessException(ErrorCode.REPORT_NOT_APPROVED);
        }
        return render(report);
    }

    /**
     * 미리보기 — 상태와 무관하게 뽑되, 승인 전이면 워터마크를 얹음.
     * 승인 전 PDF가 최종본처럼 유통되는 것을 막기 위해 워터마크는 선택이 아님.
     */
    @Transactional(readOnly = true)
    public byte[] generatePreviewPdf(Long reportId, Long actorId) {
        Report report = getReport(reportId);
        reportService.requireReadAccess(reportId, actorId);
        return render(report);
    }

    /** 템플릿 미리보기 — 저장하지 않은 빈 리포트로 실제와 같은 양식을 그림 */
    @Transactional(readOnly = true)
    public byte[] generateTemplatePreviewPdf(Long templateId) {
        ReportTemplate template = templateService.getTemplateById(templateId);
        Report blank = Report.builder()
                .study(template.getStudy()).template(template).reportType(template.getReportType())
                .build();
        return render(blank);
    }

    /** id 없는 리포트 = 템플릿 미리보기. 답 대신 빈 입력칸을 그림 */
    private static boolean isTemplatePreview(Report report) {
        return report.getId() == null;
    }

    private byte[] render(Report report) {
        // 서명은 내려받는 사람이 아니라 실제 작성자(CRA)와 승인자(PD)의 것이어야 함
        String html = buildReportHtml(report, report.getCra(), report.getApprovedBy());
        return pdfGenerator.generateFromHtml(html, buildHeader(report), buildFooter(report));
    }

    private Report getReport(Long reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
    }

    private String buildSignatureBase64(User signer) {
        if (signer.getSigImagePath() == null) return "";
        byte[] bytes = storageService.load(signer.getSigImagePath());
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private String buildReportHtml(Report report, User author, User approver) {
        var study = report.getStudy();
        var site = report.getSite();
        JsonNode cfg = headerConfig(report);

        StringBuilder b = new StringBuilder();
        b.append("""
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8">
            <style>
              body { font-family: Arial, sans-serif; font-size: 12px; margin: 0; }
              h1 { text-align: center; font-size: 18px; }
              h2 { font-size: 13px; background: #595959; color: #fff; padding: 4px 8px; margin: 18px 0 6px; }
              h3 { font-size: 12px; margin: 12px 0 4px; padding: 3px 8px; background: #e8e8e8; }
              table { width: 100%; border-collapse: collapse; margin-bottom: 12px; }
              td, th { padding: 4px 8px; border: 1px solid #ddd; text-align: left; vertical-align: top; }
              .label { background: #f5f5f5; width: 30%; font-weight: bold; }
              .q { width: 60%; }
              .sig { margin-top: 24px; display: flex; gap: 48px; }
              .sig > div { flex: 1; }
              .sig img { max-height: 60px; }
              .empty { color: #999; }
              .watermark { position: fixed; top: 38%; left: 0; width: 100%; text-align: center;
                           font-size: 64px; font-weight: bold; line-height: 1.1;
                           color: rgba(220, 38, 38, 0.13); transform: rotate(-28deg);
                           z-index: 9999; pointer-events: none; }
              .watermark span { font-size: 28px; letter-spacing: 4px; }
              .org { margin: 4px 0 2px; font-weight: bold; }
              th { background: #595959; color: #fff; font-size: 11px; }
              .no { width: 8%; text-align: center; }
              .resp { width: 18%; }
              .qtext { margin: 0; }
              .qnote { margin: 4px 0 0; font-size: 10.5px; white-space: pre-line; }
              .ai-link { margin-top: 4px; font-size: 10.5px; font-weight: bold; }
              .ai-ref { margin-top: 2px; font-size: 9.5px; color: #666; }
              /* 서술형 답변 — 질문과는 위의 'Comment' 라벨로 구분. 색·기울임은 작성자가 고른 곳에만 */
              .narr { margin: 6px 0 0; }
              .narr-label { margin: 6px 0 0; font-size: 11px; color: #666; }
              .rich p { margin: 0; }
              .rich ul, .rich ol { margin: 2px 0; padding-left: 18px; }
              .rich li p { margin: 0; }
              .rich mark { padding: 0 1px; }
              table.grid { margin: 6px 0 0; width: 100%; }
              table.grid th, table.grid td { font-size: 10.5px; padding: 3px 5px; text-align: center; }
              table.grid td.long { text-align: left; }
              /* 표만 있는 질문 — 제목 줄과 표를 한 덩어리로 */
              .wide { margin: 0 0 12px; }
              .wide-title { margin: 0; padding: 4px 8px; background: #e8e8e8; border: 1px solid #ddd;
                            border-bottom: none; font-weight: bold; }
              .wide table.grid { margin: 0; }
              .wide .narr-label { margin: 6px 0 2px; }
              .wide-empty { margin: 0; padding: 4px 8px; border: 1px solid #ddd; }
              .wide .qnote { margin-top: 4px; }
              ul { margin: 0 0 6px; padding-left: 18px; }
              li { margin: 1px 0; }
            </style>
            </head>
            <body>
            """);

        // 승인 전 문서임을 페이지마다 알림. position:fixed 는 인쇄 시 매 페이지에 반복됨
        if (isTemplatePreview(report)) {
            b.append("<div class=\"watermark\">TEMPLATE<br/><span>PREVIEW</span></div>");
        } else if (report.getStatus() != ReportStatus.APPROVED) {
            b.append("<div class=\"watermark\">NOT APPROVED<br/><span>")
             .append(esc(report.getStatus().name().replace('_', ' ')))
             .append("</span></div>");
        }

        // ── Study Information
        StringBuilder studyRows = new StringBuilder();
        row(studyRows, cfg, "studyInfo", "client", "Sponsor", study.getSponsor());
        row(studyRows, cfg, "studyInfo", "protocolNo", "Protocol No.", study.getProtocolNo());
        row(studyRows, cfg, "studyInfo", "projectCd", "Project Code", study.getProjectCd());
        row(studyRows, cfg, "studyInfo", "drug", "Drug", study.getDrug());
        if (study.getIndication() != null && !study.getIndication().isBlank()) {
            row(studyRows, cfg, "studyInfo", "indication", "Indication", study.getIndication());
        }
        row(studyRows, cfg, "studyInfo", "studyPopulation", "Study Population", study.getStudyPopulation());
        section(b, "Study Information", studyRows);

        // ── Investigator Information — IPMV 는 사이트가 아니라 약국 방문이라 싣지 않음 (장소는 Trip Information)
        if (site != null || (isTemplatePreview(report) && !ReportService.isIpmv(report))) {
            StringBuilder siteRows = new StringBuilder();
            var studySite = site != null ? reportService.findStudySite(report) : Optional.<StudySite>empty();
            row(siteRows, cfg, "siteInfo", "piName", "PI Name", studySite.map(StudySite::getPiName).orElse(null));
            row(siteRows, cfg, "siteInfo", "siteName", "Site Name", site != null ? site.getSiteName() : null);
            row(siteRows, cfg, "siteInfo", "siteNo", "Site No.", studySite.map(StudySite::getSiteNo).orElse(null));
            row(siteRows, cfg, "siteInfo", "siteAddress", "Site Address", site != null ? site.getSiteAddress() : null);
            section(b, "Investigator Information", siteRows);
        }

        // ── Trip Information : 라벨/값이 좌우로 짝지어지는 4열 표
        // IPMV 는 양식 용어가 다름 — 회차를 함께 싣고, 모니터·참석자 이름을 바꿔 부름
        boolean ipmv = ReportService.isIpmv(report);
        b.append("<h2>Trip Information</h2><table>");
        pairRow(b, cfg,
                "tripInfo", "dateOfVisit", "Date of Visit", formatVisitDate(report),
                "tripInfo", "typeOfVisit", "Type of Visit",
                report.getVisitType() != null ? report.getVisitType().getLabel() : null);
        if (ipmv) {
            wideRow(b, "IP Monitoring Visit #", String.format("%02d", report.getVersionNo()));
        }
        pairRow(b, cfg,
                "tripInfo", "monitor", ipmv ? "Unblinded Monitor" : "Monitor",
                report.getCra() != null ? report.getCra().getName() : null,
                "tripInfo", "coMonitor", "Co-Monitor",
                report.getCoMonitor() != null ? report.getCoMonitor().getName() : null);
        if (on(cfg, "tripInfo", "visitLocation")) {
            // IPMV 는 "약국 이름\n주소" 처럼 여러 줄로 적음
            wideRow(b, "Visit Location", esc(orNa(report.getVisitLocation())).replace("\n", "<br/>"));
        }
        if (on(cfg, "tripInfo", "visitAttendees")) {
            wideRow(b, ipmv ? "Pharmacy Attendees" : "Visit Attendees", attendeesHtml(report));
        }
        b.append("</table>");

        // ── 질문과 답변
        appendAnswers(b, report);
        appendAdditionalComments(b, report);
        if (isTemplatePreview(report)) appendBlankActionItems(b);
        else appendActionItems(b, report);

        // ── 서명 — 작성한 CRA 와 최종 승인한 PD. 승인 전(미리보기)이면 승인 칸은 비워 둠
        if (ReportService.isIpmv(report)) {
            appendIpmvReviewSection(b, author, approver, report);
            b.append("</body></html>");
            return b.toString();
        }
        b.append("<div class=\"sig\">");
        signatureBlock(b, "Prepared by", author, report.getSubmittedAt());
        signatureBlock(b, "Approved by", approver, report.getApprovedAt());
        b.append("</div></body></html>");
        return b.toString();
    }

    /**
     * IPMV 양식의 Review Section — Drafted(모니터 전자서명) / Finalized(Supervisor = PD 전자서명)와
     * 각자의 확인 문구. 서명 이미지가 있으면 이름 옆에 붙임
     */
    private void appendIpmvReviewSection(StringBuilder b, User monitor, User supervisor, Report report) {
        b.append("<h2>Review Section Information</h2><table>")
         .append("<tr><td colspan=\"4\"><strong>Drafted</strong></td></tr>");
        signedRow(b, "Monitor", monitor, report.getSubmittedAt());
        b.append("<tr><td colspan=\"4\"><strong>Finalized</strong></td></tr>");
        signedRow(b, "Supervisor", supervisor, report.getApprovedAt());
        b.append("<tr><td colspan=\"4\" style=\"font-size:10.5px\">")
         .append("Monitor Electronically Signed &amp; Submitted Name:<br/>")
         .append("Monitor attests that the information and/or data contained within are true and accurate.<br/><br/>")
         .append("Supervisor Electronically Signed &amp; Approved Name:<br/>")
         .append("Supervisor attests that information and/or data contained within have been reviewed for accuracy ")
         .append("and approves this document.</td></tr></table>");
    }

    private void signedRow(StringBuilder b, String who, User signer, java.time.LocalDateTime at) {
        String sig = signer != null ? buildSignatureBase64(signer) : "";
        b.append("<tr><td class=\"label\">").append(who).append(" Electronically Signed Name</td><td>")
         .append(esc(signer != null ? signer.getName() : "—"));
        if (!sig.isEmpty()) b.append("<br/><img style=\"max-height:40px\" src=\"").append(sig).append("\" />");
        b.append("</td><td class=\"label\">").append(who).append(" Electronically Signed Date/Time</td><td>")
         .append(esc(formatApprovedAt(at))).append("</td></tr>");
    }

    private void signatureBlock(StringBuilder b, String label, User signer, java.time.LocalDateTime at) {
        b.append("<div><p><strong>").append(label).append("</strong> ")
         .append(esc(signer != null ? signer.getName() : "—"))
         .append(" — ").append(esc(formatApprovedAt(at))).append("</p>");
        String sig = signer != null ? buildSignatureBase64(signer) : "";
        if (!sig.isEmpty()) {
            b.append("<img src=\"").append(sig).append("\" />");
        }
        b.append("</div>");
    }

    /** 리포트 타입별 문서 제목. 모르는 타입이면 일반 제목 */
    private static String documentTitle(String reportType) {
        return switch (reportType == null ? "" : reportType) {
            case "PSV" -> "Pre-Study Visit Report";
            case "SIV" -> "Site Initiation Visit Report";
            case "IMV" -> "Interim Monitoring Visit Report";
            case "COV" -> "Close-Out Visit Report";
            case "IPMV" -> "IP Monitoring Visit Report";
            default -> "Clinical Visit Report";
        };
    }

    /** 매 페이지 머리말 — 로고 / 제목 / 방문일 */
    private String buildHeader(Report report) {
        String logo = logoDataUri();
        return """
            <!-- padding-top 이 종이 위쪽 끝과 제목 사이 여백 -->
            <div style="width:100%%; font-family:Arial,sans-serif; font-size:15px;
                        padding:12mm 15mm 0; box-sizing:border-box;">
              <table style="width:100%%; border:none; border-collapse:collapse;">
                <tr>
                  <td style="border:none; width:18%%; vertical-align:middle;">%s</td>
                  <!-- 가장 긴 제목(Interim Monitoring Visit Report)이 한 줄에 들어가도록
                       가운데 칸을 넓히고 줄바꿈을 막는다 -->
                  <td style="border:none; text-align:center; vertical-align:middle;
                             font-size:22px; font-weight:bold; letter-spacing:0.2px;
                             white-space:nowrap;">%s</td>
                  <td style="border:none; width:22%%; text-align:right; vertical-align:middle; white-space:nowrap;">Visit Date: %s</td>
                </tr>
              </table>
            </div>
            """.formatted(
                logo.isEmpty() ? "" : "<img src=\"" + logo + "\" style=\"height:28px;\" />",
                esc(documentTitle(report.getReportType())),
                esc(orNa(docDate(report.getVisitDate()))));
    }

    /** 문서 좌측 하단의 템플릿 이름 — 어느 템플릿 버전으로 쓴 보고서인지 종이에서 확인할 수 있어야 함 */
    private String templateStamp(Report report) {
        return reportTemplate(report)
                .map(t -> t.displayName(report.getStudy().getProjectCd()))
                .orElse("");
    }

    /** 매 페이지 꼬리말. 페이지 번호는 Chromium 이 채움 */
    private String buildFooter(Report report) {
        return """
            <div style="width:100%%; font-family:Arial,sans-serif; font-size:8px; color:#333;
                        padding:0 15mm; box-sizing:border-box;">
              <table style="width:100%%; border:none; border-collapse:collapse;">
                <tr>
                  <td style="border:none; width:37%%; font-style:italic;">%s</td>
                  <td style="border:none; text-align:center;">
                    Page <span class="pageNumber"></span> of <span class="totalPages"></span>
                  </td>
                  <td style="border:none; width:37%%; text-align:right; line-height:1.3;">
                    %s<br/>%s<br/>%s
                  </td>
                </tr>
              </table>
            </div>
            """.formatted(esc(templateStamp(report)),
                    esc(companyName), esc(companyAddress), esc(companyContact));
    }

    /** 로고 파일을 data URI 로. 없으면 빈 문자열 — 로고 없이도 문서는 나와야 함 */
    private String logoDataUri() {
        if (logoPath == null || logoPath.isBlank()) return "";
        Path path = Path.of(logoPath);
        // 로고 미설정도 정상 상태이므로 조용히 넘어감
        if (!Files.exists(path)) return "";
        try {
            byte[] bytes = Files.readAllBytes(path);
            String ext = logoPath.toLowerCase().endsWith(".jpg")
                    || logoPath.toLowerCase().endsWith(".jpeg") ? "jpeg" : "png";
            return "data:image/" + ext + ";base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (IOException e) {
            log.warn("PDF 로고를 읽지 못해 로고 없이 렌더함: {}", logoPath);
            return "";
        }
    }

    /** 작성 시점에 고정된 템플릿 — 승인된 보고서의 표기가 나중에 바뀌지 않음 */
    private Optional<ReportTemplate> reportTemplate(Report report) {
        return Optional.ofNullable(report.getTemplate());
    }

    /** 헤더 표시 설정. 템플릿이 없으면 기본값 */
    private JsonNode headerConfig(Report report) {
        String raw = reportTemplate(report).map(ReportTemplate::getHeaderConfig).orElse(null);
        try {
            return objectMapper.readTree(raw != null ? raw : TemplateService.DEFAULT_HEADER_CONFIG);
        } catch (JsonProcessingException e) {
            return objectMapper.createObjectNode();   // 설정이 깨졌으면 아무것도 켜지 않음
        }
    }

    /** 설정에 없는 키는 켜진 것으로 봄 — 새 필드가 조용히 사라지지 않도록 */
    private boolean on(JsonNode cfg, String group, String key) {
        JsonNode node = cfg.path(group).path(key);
        return node.isMissingNode() || node.asBoolean(true);
    }

    private void row(StringBuilder rows, JsonNode cfg, String group, String key,
                     String label, String value) {
        if (on(cfg, group, key)) appendRow(rows, label, value);
    }

    private void appendRow(StringBuilder rows, String label, String value) {
        rows.append("<tr><td class=\"label\">").append(esc(label)).append("</td><td>")
            .append(value == null || value.isBlank() ? "<span class=\"empty\">—</span>" : esc(value))
            .append("</td></tr>");
    }

    /** 라벨/값 두 쌍을 한 줄에. 꺼진 항목은 자리를 비워 표가 어긋나지 않게 함 */
    private void pairRow(StringBuilder b, JsonNode cfg,
                         String g1, String k1, String l1, String v1,
                         String g2, String k2, String l2, String v2) {
        boolean left = on(cfg, g1, k1);
        boolean right = on(cfg, g2, k2);
        if (!left && !right) return;
        b.append("<tr>");
        b.append(left
                ? "<td class=\"label\">" + esc(l1) + "</td><td>" + esc(orNa(v1)) + "</td>"
                : "<td class=\"label\"></td><td></td>");
        b.append(right
                ? "<td class=\"label\">" + esc(l2) + "</td><td>" + esc(orNa(v2)) + "</td>"
                : "<td class=\"label\"></td><td></td>");
        b.append("</tr>");
    }

    /** 값이 긴 항목은 나머지 3칸을 병합해 한 줄을 다 씀 */
    private void wideRow(StringBuilder b, String label, String valueHtml) {
        b.append("<tr><td class=\"label\">").append(esc(label))
         .append("</td><td colspan=\"3\">").append(valueHtml).append("</td></tr>");
    }

    /** 문서에서는 빈 칸을 공백이 아니라 N/A 로 표기 */
    private static String orNa(String value) {
        return value == null || value.isBlank() ? "N/A" : value;
    }

    private void section(StringBuilder b, String title, StringBuilder rows) {
        if (rows.isEmpty()) return;
        b.append("<h2>").append(esc(title)).append("</h2><table>").append(rows).append("</table>");
    }

    /**
     * 참석자를 기관별로 묶어 Trip Information 안의 한 칸에 넣음.
     * 기관명 아래에 "이름 / 직함" 불릿 — 실제 보고서 양식과 같은 모양.
     * On-site 방문에 원격으로 들어온 사람은 직함 뒤에 "(Remote)". 방문 전체가 Remote 면 모두 원격이라 붙이지 않음
     */
    private String attendeesHtml(Report report) {
        if (isTemplatePreview(report)) return "N/A";
        var attendees = attendeeRepository.findByReportId(report.getId());
        if (attendees.isEmpty()) return "N/A";
        boolean markRemote = report.getVisitType() != VisitType.REMOTE;

        // 입력 순서를 유지해야 기관 순서가 작성자 의도대로 나옴
        Map<String, List<ReportAttendee>> byOrg = attendees.stream()
                .collect(Collectors.groupingBy(
                        a -> a.getOrganization() != null ? a.getOrganization() : "",
                        LinkedHashMap::new, Collectors.toList()));

        StringBuilder html = new StringBuilder();
        byOrg.forEach((org, members) -> {
            if (!org.isBlank()) {
                html.append("<p class=\"org\">").append(esc(org)).append("</p>");
            }
            html.append("<ul>");
            members.forEach(m -> html.append("<li>")
                    .append(esc(m.getName()))
                    .append(m.getTitle() != null && !m.getTitle().isBlank()
                            ? " / " + esc(m.getTitle()) : "")
                    .append(markRemote && m.isRemote() ? " (Remote)" : "")
                    .append("</li>"));
            html.append("</ul>");
        });
        return html.toString();
    }

    /**
     * 템플릿이 아니라 답변에서 출발해 그림 — 그때 답한 내용 그대로 나옴.
     *
     * 표는 No / Question / Response 3열 고정. 질문 하나에 입력칸이 여러 개일 수 있으므로
     * 열을 늘리는 대신 긴 서술(TEXTAREA)은 질문 아래에 깔고 나머지는 Response 칸에 쌓음.
     */
    private void appendAnswers(StringBuilder b, Report report) {
        boolean preview = isTemplatePreview(report);
        List<Cell> answers = preview ? templateCells(report.getTemplate())
                : answerRepository.findByReportIdWithSection(report.getId()).stream()
                        .map(a -> new Cell(a.getField(), a.getValue())).toList();
        if (answers.isEmpty()) return;

        b.append("<h2>Items Reviewed and Discussed</h2>");

        // 질문 단위로 묶음 — 한 질문이 한 행
        Map<Long, List<Cell>> byQuestion = answers.stream()
                .collect(Collectors.groupingBy(a -> a.field().getQuestion().getId(),
                        LinkedHashMap::new, Collectors.toList()));

        Numbering numbering = numbering(report);
        // 레이아웃은 답이 아니라 템플릿의 입력칸으로 정함 — 비워 둔 칸 때문에 모양이 바뀌지 않도록
        Map<Long, List<TemplateQuestionField>> definedFields = templateService.getFieldsByQuestions(
                byQuestion.values().stream().map(r -> r.get(0).field().getQuestion()).toList());
        // 질문 id → 그 질문에서 체크해 만든 Action Item 번호 (Action Items 표의 # 과 같음)
        Map<Long, List<Integer>> itemNos = new HashMap<>();
        if (!preview) {
            var items = actionItemRepository.findByReportIdOrderByOrderIndex(report.getId());
            for (int n = 0; n < items.size(); n++) {
                var q = items.get(n).getQuestion();
                if (q != null) itemNos.computeIfAbsent(q.getId(), k -> new ArrayList<>()).add(n + 1);
            }
        }
        Long currentSectionId = null;
        boolean started = false;
        boolean tableOpen = false;

        for (var entry : byQuestion.entrySet()) {
            var rows = entry.getValue();
            var question = rows.get(0).field().getQuestion();
            var section = question.getSection();
            Long sectionId = section != null ? section.getId() : null;

            if (!started || !Objects.equals(sectionId, currentSectionId)) {
                if (tableOpen) b.append("</table>");
                tableOpen = false;
                if (section != null && section.getSectionTitle() != null && !section.getSectionTitle().isBlank()) {
                    String secNo = numbering.sections().get(sectionId);
                    b.append("<h3>").append(secNo != null ? secNo + ". " : "")
                     .append(esc(section.getSectionTitle())).append("</h3>");
                }
                currentSectionId = sectionId;
                started = true;
            }

            // 표만 있는 질문은 Response 칸이 늘 비므로 3열 표 밖에 전체 폭으로
            if (isTableOnly(definedFields.get(question.getId()))) {
                if (tableOpen) b.append("</table>");
                tableOpen = false;
                appendWideTable(b, question, rows, numbering.questions().get(question.getId()), preview,
                        actionLink(itemNos.get(question.getId())));
                continue;
            }

            if (!tableOpen) {
                b.append("<table><tr><th class=\"no\">No</th><th>Question</th>")
                 .append("<th class=\"resp\">Response</th></tr>");
                tableOpen = true;
            }

            StringBuilder narrative = new StringBuilder();
            StringBuilder response = new StringBuilder();
            // 라벨은 Response 칸에 값이 둘 이상일 때만 의미가 있음 (서술 칸은 제외)
            long valueFieldCount = rows.stream()
                    .filter(a -> !isFullWidth(a.field().getAnswerType()))
                    .count();
            for (var a : rows) {
                var field = a.field();
                String shown = preview ? previewValue(field) : displayValue(field, a.value());
                if (isFullWidth(field.getAnswerType())) {
                    // 비어 있으면 라벨('Comment' 등)까지 통째로 뺌. 미리보기는 빈칸도 보여 줌
                    if (!preview && isBlankNarrative(field, a.value())) continue;
                    // 긴 서술은 질문 아래에. 입력칸이 여럿이면 라벨을 앞에 붙임
                    if (field.getFieldLabel() != null && !field.getFieldLabel().isBlank()) {
                        narrative.append("<p class=\"narr-label\">")
                                 .append(esc(field.getFieldLabel())).append("</p>");
                    }
                    // <p> 안에는 표를 넣을 수 없어 표는 그대로 붙임
                    if (field.getAnswerType() == AnswerType.TABLE) {
                        narrative.append(shown);
                    } else {
                        // 서식 있는 답변은 문단·목록을 담으므로 <p> 가 아니라 <div>
                        narrative.append(RichText.isRich(a.value()) ? "<div class=\"narr rich\">" : "<div class=\"narr\">")
                                 .append(shown).append("</div>");
                    }
                } else {
                    boolean labelled = valueFieldCount > 1
                            && field.getFieldLabel() != null && !field.getFieldLabel().isBlank();
                    response.append("<div>")
                            .append(labelled ? esc(field.getFieldLabel()) + ": " : "")
                            .append(shown)
                            .append("</div>");
                }
            }

            b.append("<tr><td class=\"no\">").append(numbering.questions().getOrDefault(question.getId(), ""))
             .append("</td>")
             .append("<td><p class=\"qtext\">").append(esc(question.getLabel())).append("</p>")
             .append(narrative)
             .append(question.getNote() == null || question.getNote().isBlank() ? ""
                     : "<p class=\"qnote\">" + esc(question.getNote()) + "</p>")
             .append("</td>")
             .append("<td class=\"resp\">")
             .append(response.isEmpty() ? "<span class=\"empty\">—</span>" : response)
             .append(actionLink(itemNos.get(question.getId())))
             .append("</td></tr>");
        }
        if (tableOpen) b.append("</table>");
    }

    /** 입력칸이 모두 TABLE 인 질문 */
    private static boolean isTableOnly(List<TemplateQuestionField> fields) {
        return fields != null && !fields.isEmpty()
                && fields.stream().allMatch(f -> f.getAnswerType() == AnswerType.TABLE);
    }

    /** 표만 있는 질문 — 질문이 제목 줄, 그 아래 표, 안내문(범례)은 표 밑에 */
    private void appendWideTable(StringBuilder b, TemplateQuestion question, List<Cell> rows,
                                 String no, boolean preview, String actionLink) {
        b.append("<div class=\"wide\"><p class=\"wide-title\">")
         .append(no == null ? "" : no.contains(".") ? no + " " : no + ". ")
         .append(esc(question.getLabel())).append("</p>");
        boolean any = false;
        for (var a : rows) {
            var field = a.field();
            if (!preview && isBlankNarrative(field, a.value())) continue;
            // 표가 여럿일 때만 라벨로 구분
            if (rows.size() > 1 && field.getFieldLabel() != null && !field.getFieldLabel().isBlank()) {
                b.append("<p class=\"narr-label\">").append(esc(field.getFieldLabel())).append("</p>");
            }
            b.append(preview ? previewValue(field) : displayValue(field, a.value()));
            any = true;
        }
        if (!any) b.append("<p class=\"wide-empty empty\">—</p>");
        if (question.getNote() != null && !question.getNote().isBlank()) {
            b.append("<p class=\"qnote\">").append(esc(question.getNote())).append("</p>");
        }
        b.append(actionLink).append("</div>");
    }

    /** 질문에서 체크한 Action Item 표시 — "☒ Action Item #1, #2". 없으면 빈 문자열 */
    private static String actionLink(List<Integer> nos) {
        if (nos == null || nos.isEmpty()) return "";
        return "<div class=\"ai-link\">&#9746; Action Item "
                + nos.stream().map(n -> "#" + n).collect(Collectors.joining(", ")) + "</div>";
    }

    /** 질문 입력칸과 그 값 — 미리보기는 값 없이 템플릿 입력칸만 */
    private record Cell(TemplateQuestionField field, String value) {}

    /** 템플릿의 모든 입력칸 — 답변 조회(findByReportIdWithSection)와 같은 순서 */
    private List<Cell> templateCells(ReportTemplate template) {
        Map<Long, Integer> sectionOrder = new HashMap<>();
        templateService.getSections(template.getId()).forEach(s -> sectionOrder.put(s.getId(), s.getOrderIndex()));
        List<TemplateQuestion> questions = new ArrayList<>(templateService.getQuestions(template.getId()));
        questions.sort(Comparator
                .comparingInt((TemplateQuestion q) -> q.getSection() == null ? -1
                        : sectionOrder.getOrDefault(q.getSection().getId(), 9999))
                .thenComparingLong(q -> q.getSection() == null ? 0L : q.getSection().getId())
                .thenComparingInt(TemplateQuestion::getOrderIndex));
        Map<Long, List<TemplateQuestionField>> fields = templateService.getFieldsByQuestions(questions);
        List<Cell> cells = new ArrayList<>();
        for (TemplateQuestion q : questions) {
            fields.getOrDefault(q.getId(), List.of()).forEach(f -> cells.add(new Cell(f, null)));
        }
        return cells;
    }

    /** 미리보기 빈칸 — 선택형은 선택지, 표는 머리줄과 빈 행 */
    private String previewValue(TemplateQuestionField field) {
        String empty = "<span class=\"empty\">—</span>";
        return switch (field.getAnswerType()) {
            case TABLE -> {
                StringBuilder t = new StringBuilder("<table class=\"grid\"><tr>");
                field.columns().forEach(c -> t.append("<th>").append(esc(c.label())).append("</th>"));
                t.append("</tr>");
                String blankRow = "<tr>" + "<td>&nbsp;</td>".repeat(field.columns().size()) + "</tr>";
                yield t.append(blankRow.repeat(3)).append("</table>").toString();
            }
            case SINGLE_SELECT, MULTI_SELECT -> field.getResponse() == null || field.getResponse().isBlank() ? empty
                    : "<span class=\"empty\">" + esc(String.join(" / ", field.getResponse().split(","))) + "</span>";
            default -> empty;
        };
    }

    /** 섹션 id → "2", 질문 id → "2.1" 또는 섹션 밖 질문이면 "1" */
    private record Numbering(Map<Long, String> sections, Map<Long, String> questions) {}

    /**
     * 작성 화면·에디터와 같은 번호 (lib/numbering.ts 와 같은 규칙).
     * 섹션 밖 질문(제목 없는 섹션, 예전의 섹션 없는 질문) 하나가 섹션 하나와 같은 단계라 번호를 이어 받음 —
     * 예) 1 질문, 2. 섹션(2.1, 2.2), 3 질문, 4. 섹션(4.1).
     * 답한 질문만 싣지만 번호는 템플릿 기준이라 비워 둔 질문이 있어도 화면과 어긋나지 않음
     */
    private Numbering numbering(Report report) {
        Map<Long, String> sections = new HashMap<>();
        Map<Long, String> questions = new HashMap<>();
        ReportTemplate template = report.getTemplate();
        if (template == null) return new Numbering(sections, questions);

        List<TemplateSection> sectionList = templateService.getSections(template.getId());
        List<TemplateQuestion> questionList = templateService.getQuestions(template.getId());
        int top = 0;
        // 섹션 없는 질문(예전 데이터)은 맨 앞
        for (TemplateQuestion q : questionList) {
            if (q.getSection() == null) questions.put(q.getId(), String.valueOf(++top));
        }
        for (TemplateSection s : sectionList) {
            boolean untitled = s.getSectionTitle() == null || s.getSectionTitle().isBlank();
            String secNo = untitled ? null : String.valueOf(++top);
            if (secNo != null) sections.put(s.getId(), secNo);
            int j = 1;
            for (TemplateQuestion q : questionList) {
                if (q.getSection() == null || !s.getId().equals(q.getSection().getId())) continue;
                questions.put(q.getId(), untitled ? String.valueOf(++top) : secNo + "." + j++);
            }
        }
        return new Numbering(sections, questions);
    }

    /** 보고서 말미의 자유 코멘트. 조치 항목과 마찬가지로 비어 있으면 섹션 자체를 싣지 않음 */
    private void appendAdditionalComments(StringBuilder b, Report report) {
        String comments = report.getAdditionalComments();
        if (isTemplatePreview(report)) {
            b.append("<h2>Additional Comments</h2><table><tr><td><span class=\"empty\">—</span></td></tr></table>");
            return;
        }
        if (comments == null || comments.isBlank()) return;
        b.append("<h2>Additional Comments</h2><table><tr><td class=\"rich\">")
         .append(RichText.toHtml(comments))
         .append("</td></tr></table>");
    }

    /** 조치 항목. 없으면 섹션 자체를 싣지 않음 */
    private void appendActionItems(StringBuilder b, Report report) {
        Long reportId = report.getId();
        var items = actionItemRepository.findByReportIdOrderByOrderIndex(reportId);
        if (items.isEmpty()) return;
        Map<Long, String> questionNos = items.stream().anyMatch(i -> i.getQuestion() != null)
                ? numbering(report).questions() : Map.of();

        b.append("<h2>Action Items</h2><table>")
         .append("<tr><th class=\"no\">#</th><th>Identified Date</th><th>Description</th><th>Interim/Final Description</th>")
         .append("<th>Assigned to</th><th>Status and Resolved Date</th></tr>");
        int no = 0;
        var firstReportIds = actionItemRepository.findFirstReportIds(items.stream()
                .map(i -> i.getSourceItem() != null ? i.getSourceItem().getId() : null).toList());
        for (ReportActionItem i : items) {
            String status = ReportActionItem.displayStatus(i.getStatus(),
                    i.getSourceItem() != null ? firstReportIds.get(i.getSourceItem().getId()) : null, reportId);
            String resolved = i.getResolvedDate() != null
                    ? status + " (" + docDate(i.getResolvedDate()) + ")" : status;
            b.append("<tr><td class=\"no\">").append(++no).append("</td><td style=\"white-space:nowrap\">")
             .append(esc(orNa(docDate(i.getIdentifiedDate()))))
             .append("</td><td>").append(esc(orNa(i.getDescription())))
             // 질문에서 체크해 만든 항목이면 출처 질문 번호
             .append(i.getQuestion() == null ? ""
                     : "<div class=\"ai-ref\">Q " + esc(questionNos.getOrDefault(i.getQuestion().getId(), ""))
                       + "</div>")
             .append("</td><td>").append(esc(orNa(i.getInterimDescription())))
             .append("</td><td>").append(esc(orNa(i.getAssignedTo())))
             .append("</td><td>").append(esc(resolved)).append("</td></tr>");
        }
        b.append("</table>");
    }

    /** 템플릿 미리보기 — 머리줄과 빈 행 하나 */
    private void appendBlankActionItems(StringBuilder b) {
        b.append("<h2>Action Items</h2><table>")
         .append("<tr><th class=\"no\">#</th><th>Identified Date</th><th>Description</th><th>Interim/Final Description</th>")
         .append("<th>Assigned to</th><th>Status and Resolved Date</th></tr>")
         .append("<tr>").append("<td>&nbsp;</td>".repeat(6)).append("</tr></table>");
    }

    /** 긴 서술과 표는 Response 칸에 넣지 않고 질문 아래에 전체 폭으로 깖 */
    private static boolean isFullWidth(AnswerType type) {
        return type == AnswerType.TEXTAREA || type == AnswerType.TABLE;
    }

    /** 질문 아래 서술·표 칸이 비었는지 — 빈 문단만 있는 서식 답변, 행이 없는 표도 빈 것으로 봄 */
    private static boolean isBlankNarrative(TemplateQuestionField field, String raw) {
        if (raw == null || raw.isBlank()) return true;
        if (field.getAnswerType() == AnswerType.TABLE) return TableColumn.parseRows(raw).isEmpty();
        return RichText.toHtml(raw).isBlank();
    }

    /** TABLE 답변 — 템플릿의 열 순서대로 머리줄, 저장된 행마다 한 줄 */
    private String tableHtml(TemplateQuestionField field, String raw) {
        var columns = field.columns();
        StringBuilder t = new StringBuilder("<table class=\"grid\"><tr>");
        columns.forEach(c -> t.append("<th>").append(esc(c.label())).append("</th>"));
        t.append("</tr>");
        for (var row : TableColumn.parseRows(raw)) {
            t.append("<tr>");
            for (var c : columns) {
                String v = row.get(c.key());
                t.append(TableColumn.TEXTAREA.equals(c.type()) ? "<td class=\"long\">" : "<td>")
                 .append(v != null ? esc(v).replace("\n", "<br/>") : "")
                 .append("</td>");
            }
            t.append("</tr>");
        }
        return t.append("</table>").toString();
    }

    private String displayValue(TemplateQuestionField field, String raw) {
        if (raw == null || raw.isBlank()) return "<span class=\"empty\">—</span>";
        if (field.getAnswerType() == AnswerType.TABLE) {
            return tableHtml(field, raw);
        }
        if (field.getAnswerType() == AnswerType.MULTI_SELECT) {
            try {
                List<String> picked = objectMapper.readValue(raw, new TypeReference<List<String>>() {});
                return esc(String.join(", ", picked));
            } catch (JsonProcessingException e) {
                return esc(raw);
            }
        }
        if (field.getAnswerType() == AnswerType.DATE) {
            return esc(docDate(LocalDate.parse(raw)));
        }
        if (field.getAnswerType() == AnswerType.TEXTAREA) {
            return RichText.toHtml(raw);
        }
        return esc(raw).replace("\n", "<br/>");
    }

    /** 승인 시각. ISO 타임스탬프를 그대로 노출하지 않음 */
    private static String formatApprovedAt(java.time.LocalDateTime at) {
        return at != null ? at.format(APPROVED_AT).toUpperCase(Locale.ENGLISH) : "N/A";
    }

    /** 14 DEC 2026 */
    private static String docDate(LocalDate date) {
        return date != null ? date.format(DOC_DATE).toUpperCase(Locale.ENGLISH) : null;
    }

    /** 사용자 입력이 그대로 들어가므로 이스케이프 필수 */
    private static String esc(String raw) {
        if (raw == null) return "";
        return raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                  .replace("\"", "&quot;");
    }

    /** 방문일 표기 — 종료일이 있으면 기간으로 */
    private String formatVisitDate(Report report) {
        if (report.getVisitDate() == null) return "";
        // 종료일이 없거나 시작일과 같으면 하루짜리 방문
        if (report.getVisitEndDate() == null || report.getVisitEndDate().equals(report.getVisitDate())) {
            return docDate(report.getVisitDate());
        }
        return docDate(report.getVisitDate()) + " ~ " + docDate(report.getVisitEndDate());
    }

}
