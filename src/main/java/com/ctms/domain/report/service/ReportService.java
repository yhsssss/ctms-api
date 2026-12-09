package com.ctms.domain.report.service;

import com.ctms.common.RichText;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.dto.ReportSummaryDto;
import com.ctms.domain.report.entity.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.ctms.domain.report.repository.*;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.site.entity.SiteActionItem;
import com.ctms.domain.site.repository.SiteRepository;
import com.ctms.domain.site.service.SiteActionItemService;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.study.entity.StudyMember;
import com.ctms.domain.study.entity.StudySite;
import com.ctms.domain.study.repository.StudyMemberRepository;
import com.ctms.domain.study.repository.StudySiteRepository;
import com.ctms.domain.template.entity.ReportTemplate;
import com.ctms.domain.template.entity.TableColumn;
import com.ctms.domain.template.entity.TemplateQuestion;
import com.ctms.domain.template.entity.TemplateQuestionField;
import com.ctms.domain.template.repository.ReportTemplateRepository;
import com.ctms.domain.template.repository.TemplateQuestionFieldRepository;
import com.ctms.domain.template.repository.TemplateQuestionRepository;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.storage.StorageService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    /**
     * 스터디 + 사이트당 1건만 존재할 수 있는 리포트 타입.
     * PSV(사전 실사) · SIV(개시 방문) · COV(종료 방문)는 사이트 생애주기에 한 번뿐인 방문이라 반복되지 않음.
     * IMV(정기 모니터링)만 스터디 기간 내내 반복됨 — 단 COV 를 만든 사이트에는 IMV 를 더 만들 수 없음.
     * reportType이 아직 enum이 아니라 문자열이라 여기서 문자열 집합으로 둠.
     */
    private static final Set<String> SINGLE_PER_SITE_TYPES = Set.of("PSV", "SIV", "COV");

    private final ReportRepository reportRepository;
    private final ReportAnswerRepository answerRepository;
    private final ReportAttendeeRepository attendeeRepository;
    private final ReportHistoryRepository historyRepository;
    private final ReportSnapshotRepository snapshotRepository;
    private final ReportActionItemRepository actionItemRepository;
    private final SiteActionItemService siteActionItemService;
    private final ReportAttachmentRepository attachmentRepository;
    private final ReportMapper reportMapper;
    private final StudyRepository studyRepository;
    private final StudySiteRepository studySiteRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final SiteRepository siteRepository;
    private final UserRepository userRepository;
    private final TemplateQuestionFieldRepository fieldRepository;
    private final TemplateQuestionRepository questionRepository;
    private final ReportTemplateRepository templateRepository;
    private final StorageService storageService;
    private final ObjectMapper objectMapper;
    private final ReportHistoryService historyService;
    private final ReportCommentRepository commentRepository;

    @Transactional
    public Report createDraft(Long studyId, Long siteId, String reportType,
                              VisitType visitType, Long actorId) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
        if (IPMV.equals(reportType)) {
            return createIpmv(study, visitType, actorId);
        }
        if (siteId == null) {
            throw new BusinessException(ErrorCode.SITE_NOT_FOUND);
        }
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
        // PSV - site_no 필요 없음
        if (!"PSV".equals(reportType)) {
            boolean notSelected = studySiteRepository.findByStudyIdAndSiteId(studyId, siteId)
                    .filter(ss -> ss.getSiteNo() == null)
                    .isPresent();
            if (notSelected) {
                throw new BusinessException(ErrorCode.SITE_NO_REQUIRED);
            }
        }
        // 템플릿이 없으면 리포트를 만들 수 없음.
        // 여기서 잡은 버전을 리포트에 고정 — 이후 템플릿이 바뀌어도 이 보고서는 그대로
        ReportTemplate template = templateRepository
                .findByStudyIdAndReportTypeAndIsActiveTrue(studyId, reportType)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_TEMPLATE_REQUIRED));

        // 리포트 작성자 => 해당 스터디 - Site 담당 CRA
        User assignedCra = requireAssignedCra(studyId, siteId);
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        /*
         * PM 은 리포트를 생성 불가
         */
        if (actor.getRole() == Role.PM) {
            throw new BusinessException(ErrorCode.REPORT_CREATE_CRA_ONLY);
        }
        requireAssignedCraOrManager(actor, assignedCra);

        // 권한 확인 뒤에 검사함 — 권한 없는 사용자에게 리포트 존재 여부를 알리지 않기 위해
        if (SINGLE_PER_SITE_TYPES.contains(reportType)
                && reportRepository.existsByStudyIdAndSiteIdAndReportType(studyId, siteId, reportType)) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
        }
        if ("IMV".equals(reportType)
                && reportRepository.existsByStudyIdAndSiteIdAndReportType(studyId, siteId, "COV")) {
            throw new BusinessException(ErrorCode.REPORT_SITE_CLOSED_OUT);
        }

        int nextVersion = reportRepository.findMaxVersionNo(studyId, siteId, reportType).orElse(0) + 1;

        Report report = Report.builder()
                .study(study).site(site).cra(assignedCra)
                .reportType(reportType).template(template).versionNo(nextVersion)
                .visitType(visitType)
                .status(ReportStatus.DRAFT)
                .build();
        reportRepository.save(report);
        // report.cra 가 아니라 실제로 만든 사람을 남김 — PM이 CRA 대신 만들 수 있음
        historyService.record(report, actorId, ReportAction.CREATED, null, ReportStatus.DRAFT, null);
        return report;
    }

    // ── IPMV (IP Monitoring Visit) ────────────────────────────────────────────────
    // 사이트가 아니라 약국 방문이라 스터디 단위(site 없음). 장소는 visitLocation 에 직접 입력.
    // 목록은 Monitoring Reports 에 함께 (searchWithIpmv).
    // 작성자는 스터디 IP Monitor 1명(역할 무관), 리뷰는 다른 리포트처럼 PM/PA → PD.
    // 작성·리뷰 중에는 IP Monitor · 스터디 PM · ADMIN 만, 승인되면 다른 리포트처럼 Final Reports 에서 모두 열람

    public static final String IPMV = "IPMV";

    public static boolean isIpmv(Report report) {
        return IPMV.equals(report.getReportType());
    }

    public static boolean isIpMonitor(Report report, User actor) {
        User m = report.getStudy().getIpMonitor();
        return m != null && m.getId().equals(actor.getId());
    }

    /** 회차(IP Monitoring Visit #)는 스터디별로 1, 2, 3 … */
    private Report createIpmv(Study study, VisitType visitType, Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (study.getIpMonitor() == null || !study.getIpMonitor().getId().equals(actorId)) {
            throw new BusinessException(ErrorCode.IPMV_MONITOR_ONLY);
        }
        ReportTemplate template = templateRepository
                .findByStudyIdAndReportTypeAndIsActiveTrue(study.getId(), IPMV)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_TEMPLATE_REQUIRED));
        int nextVersion = reportRepository.findMaxVersionNoOfStudy(study.getId(), IPMV).orElse(0) + 1;
        Report report = Report.builder()
                .study(study).site(null).cra(actor)
                .reportType(IPMV).template(template).versionNo(nextVersion)
                .visitType(visitType != null ? visitType : VisitType.ON_SITE)
                .status(ReportStatus.DRAFT)
                .build();
        reportRepository.save(report);
        historyService.record(report, actorId, ReportAction.CREATED, null, ReportStatus.DRAFT, null);
        return report;
    }

    /**
     * IPMV 목록 — ADMIN 은 전부, 그 밖에는 IP Monitor 인 스터디(초안 포함)와 PM 멤버인 스터디(초안 제외).
     * 두 범위가 섞이면 초안 노출이 어긋나므로 따로 가져와 합침
     */
    @Transactional(readOnly = true)
    public List<ReportSummaryDto> searchIpmv(Long studyId, String status, Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (actor.getRole() == Role.ADMIN) {
            return reportMapper.findReportsByCondition(studyId, null, IPMV, status, null, null, null, false, true);
        }
        Map<Long, ReportSummaryDto> byId = new LinkedHashMap<>();
        reportMapper.findReportsByCondition(studyId, null, IPMV, status, null,
                        studyRepository.findIdsByIpMonitorId(actorId), null, false, true)
                .forEach(r -> byId.put(r.getId(), r));
        if (actor.getRole() == Role.PM) {
            reportMapper.findReportsByCondition(studyId, null, IPMV, status, null,
                            studyMemberRepository.findStudyIdsByUserId(actorId), null, true, true)
                    .forEach(r -> byId.putIfAbsent(r.getId(), r));
        }
        return byId.values().stream()
                .sorted(Comparator.comparing(ReportSummaryDto::getCreateDttm).reversed())
                .toList();
    }

    @Transactional
    public Report saveDraft(Long reportId, LocalDate visitDate, LocalDate visitEndDate,
                            VisitType visitType,
                            String visitLocation, String additionalComments, Long coMonitorId,
                            List<AnswerInput> answers, List<AttendeeInput> attendees,
                            List<ActionItemInput> actionItems,
                            String changeReason, Integer editVersion, Long actorId) {
        Report report = getById(reportId);
        User actor = requireWriteAccess(report, actorId);
        boolean underReview = requireEditableBy(report, actor);
        // 리뷰 중인 리포트를 고치는 것이면 사유를 받도록
        if (underReview && (changeReason == null || changeReason.isBlank())) {
            throw new BusinessException(ErrorCode.CHANGE_REASON_REQUIRED);
        }
        if (visitEndDate != null && visitDate != null && visitEndDate.isBefore(visitDate)) {
            throw new BusinessException(ErrorCode.VISIT_DATE_RANGE_INVALID);
        }
        // 화면을 연 뒤 다른 사람이 저장했으면 거부 — 답변·참석자·조치 항목을 통째로 덮어쓰는 저장이라
        report.checkAndBumpEditVersion(editVersion);
        User coMonitor = coMonitorId != null
                ? userRepository.findById(coMonitorId).orElse(null) : null;
        report.updateDraft(visitDate, visitEndDate, visitType, visitLocation,
                RichText.sanitize(additionalComments), coMonitor);
        saveAnswers(report, answers);
        saveAttendees(report, attendees);
        saveActionItems(report, actionItems, actorId);
        reportRepository.bumpUpdateDttm(reportId);
        // 리뷰 중인 리포트를 고친 것은 이력에 남기도록
        if (underReview) {
            historyService.record(report, actorId, ReportAction.EDITED, null, null, changeReason);
        }
        return report;
    }

    /**
     * 상태별 편집 권한. 누가(담당 PM · PD) 인지는 requireWriteAccess 가 먼저 거름.
     * <ul>
     *   <li>DRAFT / REVISION_REQUESTED — 담당 CRA와 ADMIN</li>
     *   <li>IN_REVIEW / PD_REVIEW — 그 단계의 리뷰어(담당 PM · PD)와 ADMIN. CRA는 제출을 취소해야 고칠 수 있다</li>
     *   <li>SUBMITTED — 아무도 못 고친다. PM이 고치려면 먼저 리뷰에 착수해야 한다</li>
     *   <li>APPROVED — 아무도 못 고친다 (엔티티에서 막는다)</li>
     * </ul>
     * @return 리뷰 중인 리포트를 고치는 중이면 true (이력과 변경 사유가 필요한 경우)
     */
    private boolean requireEditableBy(Report report, User actor) {
        ReportStatus status = report.getStatus();
        if (status == ReportStatus.DRAFT || status == ReportStatus.REVISION_REQUESTED) {
            return false;   // 작성 구간 — requireWriteAccess 로 충분하다
        }
        if (!isUnderReview(status)
                || (actor.getRole() != Role.PM && actor.getRole() != Role.ADMIN)) {
            throw new BusinessException(ErrorCode.REPORT_LOCKED_FOR_REVIEW);
        }
        return true;
    }

    private static boolean isUnderReview(ReportStatus status) {
        return status == ReportStatus.IN_REVIEW || status == ReportStatus.PD_REVIEW;
    }

    /** 제출 취소 — SUBMITTED 상태에서만. 되돌린 뒤에도 제출 스냅샷은 그대로 남는다 */
    @Transactional
    public void withdraw(Long reportId, Long actorId) {
        Report report = getById(reportId);
        requireWriteAccess(report, actorId);
        ReportStatus fromStatus = report.getStatus();
        report.withdraw();
        historyService.record(report, actorId, ReportAction.WITHDRAWN,
                fromStatus, report.getStatus(), null);
    }

    /**
     * 리뷰 요청. REVISION_REQUESTED 상태에서 부르면 재제출로 처리함 —
     * 제출 경로가 이것 하나뿐이라 여기서 분기하지 않으면 재수정 요청을 받은 리포트를 다시 낼 방법이 없음.
     */
    @Transactional
    public void submit(Long reportId, Long actorId) {
        Report report = getById(reportId);
        requireWriteAccess(report, actorId);
        requireRequiredAnswers(report);

        ReportStatus fromStatus = report.getStatus();
        ReportAction action;
        if (fromStatus == ReportStatus.REVISION_REQUESTED) {
            report.resubmit();
            action = ReportAction.RESUBMITTED;
        } else {
            report.submit();
            action = ReportAction.SUBMITTED;
        }
        historyService.record(report, actorId, action, fromStatus, report.getStatus(), null);
        saveSnapshot(report);
    }

    /**
     * 제출 시점의 리포트 전체를 snpshot 저장..
     */
    private void saveSnapshot(Report report) {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("visitDate", asText(report.getVisitDate()));
        header.put("visitEndDate", asText(report.getVisitEndDate()));
        header.put("visitType", report.getVisitType() != null ? report.getVisitType().name() : null);
        header.put("visitLocation", report.getVisitLocation());
        header.put("additionalComments", report.getAdditionalComments());
        header.put("coMonitorName", report.getCoMonitor() != null ? report.getCoMonitor().getName() : null);

        // 답변은 fieldId 를 키로 — 화면이 입력칸 단위로 그려지므로 그대로 대조할 수 있다
        Map<String, String> answers = new LinkedHashMap<>();
        answerRepository.findByReportId(report.getId())
                .forEach(a -> answers.put(String.valueOf(a.getField().getId()), a.getValue()));

        // remote 는 이번에 추가됨 — 예전 제출본에는 없으므로 화면은 없으면 false 로 봄
        List<Map<String, Object>> attendees = attendeeRepository.findByReportId(report.getId()).stream()
                .map(a -> Map.<String, Object>of(
                        "organization", String.valueOf(a.getOrganization()),
                        "name", String.valueOf(a.getName()),
                        "title", String.valueOf(a.getTitle()),
                        "remote", a.isRemote()))
                .toList();

        Map<String, Object> payload = new LinkedHashMap<>();
        // Action Items Section
        List<Map<String, String>> items = actionItemRepository
                .findByReportIdOrderByOrderIndex(report.getId()).stream()
                .map(i -> {
                    Map<String, String> m = new LinkedHashMap<String, String>();
                    m.put("identifiedDate", asText(i.getIdentifiedDate()));
                    m.put("description", i.getDescription());
                    m.put("interimDescription", i.getInterimDescription());
                    m.put("assignedTo", i.getAssignedTo());
                    m.put("status", i.getStatus());
                    m.put("resolvedDate", asText(i.getResolvedDate()));
                    m.put("questionId", i.getQuestion() != null ? String.valueOf(i.getQuestion().getId()) : null);
                    return m;
                })
                .toList();

        payload.put("header", header);
        payload.put("answers", answers);
        payload.put("attendees", attendees);
        payload.put("actionItems", items);

        try {
            int seq = snapshotRepository.findMaxSeq(report.getId()).orElse(0) + 1;
            snapshotRepository.save(
                    ReportSnapshot.of(report, seq, objectMapper.writeValueAsString(payload)));
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    private static String asText(LocalDate date) {
        return date != null ? date.toString() : null;
    }

    /** 현재 상태와 비교할 기준이 되는 가장 최근 제출본 */
    @Transactional(readOnly = true)
    public Optional<ReportSnapshot> getLatestSnapshot(Long reportId, Long actorId) {
        requireReviewAccess(reportId, actorId);
        return snapshotRepository.findFirstByReportIdOrderBySeqDesc(reportId);
    }

    @Transactional
    public void delete(Long reportId, Long actorId) {
        Report report = getById(reportId);
        requireWriteAccess(report, actorId);
        // DRAFT 또는 REVISION_REQUESTED 상태만 삭제 허용
        if (report.getStatus() != ReportStatus.DRAFT && report.getStatus() != ReportStatus.REVISION_REQUESTED) {
            throw new BusinessException(ErrorCode.REPORT_STATUS_INVALID);
        }
        answerRepository.deleteByReportId(reportId);
        attendeeRepository.deleteByReportId(reportId);
        attachmentRepository.findByReportId(reportId).forEach(a -> storageService.delete(a.getFilePath()));
        attachmentRepository.deleteByReportId(reportId);
        commentRepository.deleteByReportId(reportId);
        historyRepository.deleteByReportId(reportId);
        snapshotRepository.deleteByReportId(reportId);
        actionItemRepository.deleteByReportId(reportId);
        reportRepository.deleteById(reportId);
    }

    @Transactional
    public ReportAttachment uploadAttachment(Long reportId, MultipartFile file, Long uploaderId) {
        Report report = getById(reportId);
        User uploader = requireWriteAccess(report, uploaderId);
        String path = storageService.store(file, "reports/" + reportId);
        return attachmentRepository.save(
                ReportAttachment.of(report, file.getOriginalFilename(), path, file.getContentType(), uploader));
    }

    /** 승인된 리포트 — 역할·담당과 관계없이 모두 열람 가능 (PSV|SIV|IMV|COV|IPMV) */
    @Transactional(readOnly = true)
    public List<ReportSummaryDto> searchFinal(Long studyId, Long siteId, String reportType) {
        String approved = ReportStatus.APPROVED.name();
        List<ReportSummaryDto> rows = new ArrayList<>();
        if (!IPMV.equals(reportType)) {
            rows.addAll(reportMapper.findReportsByCondition(studyId, siteId, reportType, approved,
                    null, null, null, false, false));
        }
        if (siteId == null && (reportType == null || IPMV.equals(reportType))) {
            rows.addAll(reportMapper.findReportsByCondition(studyId, null, IPMV, approved,
                    null, null, null, false, true));
        }
        return rows;
    }

    /** Monitoring Reports 목록 — 사이트 리포트 + IPMV(IPMV 열람 범위) */
    @Transactional(readOnly = true)
    public List<ReportSummaryDto> searchWithIpmv(Long studyId, Long siteId, String reportType,
                                                 String status, Long craId, Long actorId) {
        List<ReportSummaryDto> rows = new ArrayList<>();
        if (!IPMV.equals(reportType)) {
            rows.addAll(search(studyId, siteId, reportType, status, craId, actorId));
        }
        // 사이트·담당 CRA 로 거르면 IPMV 는 해당 없음
        if (siteId == null && craId == null && (reportType == null || IPMV.equals(reportType))) {
            rows.addAll(searchIpmv(studyId, status, actorId));
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public List<ReportSummaryDto> search(Long studyId, Long siteId, String reportType,
                                         String status, Long craId, Long actorId) {
        ReportScope scope = scopeFor(actorId);
        return reportMapper.findReportsByCondition(studyId, siteId, reportType, status, craId,
                scope.studyIds(), scope.craId(), scope.excludeDraft(), false);
    }

    /**
     * 역할별 리포트 열람 범위.
     * <ul>
     *   <li>CRA — 소속 스터디 <em>이면서</em> 본인이 담당인 리포트만</li>
     *   <li>PM — 멤버인 스터디의 리포트만, 단 남이 작성 중인 DRAFT 는 제외</li>
     *   <li>ADMIN — 제한 없음</li>
     * </ul>
     * studyIds / craId 가 null 이면 그 조건을 걸지 않는다는 뜻이다.
     */
    public record ReportScope(List<Long> studyIds, Long craId, boolean excludeDraft) {}

    /** 대시보드 집계도 목록과 같은 범위를 써야 숫자와 목록이 어긋나지 않는다 */
    @Transactional(readOnly = true)
    public ReportScope scopeFor(Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (actor.getRole() == Role.CRA) {
            return new ReportScope(studyMemberRepository.findStudyIdsByUserId(actorId), actorId, false);
        }
        if (actor.getRole() == Role.PM) {
            return new ReportScope(studyMemberRepository.findStudyIdsByUserId(actorId), null, true);
        }
        return new ReportScope(null, null, false);
    }

    // ── 리뷰 단계의 사람 — ReviewService 와 같은 판단을 쓰도록 여기 한 곳에 둠 ────────────────

    /** 이 스터디의 PM 멤버인가 (PD 포함) */
    public boolean isStudyPm(Report report, User actor) {
        return actor.getRole() == Role.PM
                && studyMemberRepository.existsByStudyIdAndUserId(report.getStudy().getId(), actor.getId());
    }

    /** 이 스터디의 PD — 지정 전이면 empty */
    public Optional<User> studyPd(Report report) {
        return studyMemberRepository.findPdOfStudy(report.getStudy().getId()).map(StudyMember::getUser);
    }

    public boolean isStudyPd(Report report, User actor) {
        return studyPd(report).map(pd -> pd.getId().equals(actor.getId())).orElse(false);
    }

    public static boolean isReviewer(Report report, User actor) {
        return report.getReviewer() != null && report.getReviewer().getId().equals(actor.getId());
    }

    /**
     * 화면에 띄울 버튼 — 서버 규칙(requireWriteAccess · ReviewService)과 같은 판단.
     * 화면이 역할·멤버 여부를 따로 추측하지 않도록 서버가 계산해서 내려줌
     */
    public record ReportPermissions(boolean canEdit, boolean canSubmit, boolean canWithdraw, boolean canDelete,
                                    boolean canStartReview, boolean canTakeOver, boolean canSendToPd,
                                    boolean canSendBack, boolean canApprove) {}

    private ReportPermissions permissionsFor(Report report, User actor, Optional<StudySite> studySite) {
        ReportStatus s = report.getStatus();
        boolean authoring = s == ReportStatus.DRAFT || s == ReportStatus.REVISION_REQUESTED;
        boolean submitted = s == ReportStatus.SUBMITTED;

        if (actor.getRole() == Role.ADMIN) {
            return new ReportPermissions(authoring || isUnderReview(s), authoring, submitted, authoring,
                    false, false, false, false, false);
        }
        // IPMV 작성자는 사이트 담당 CRA 가 아니라 스터디 IP Monitor (역할 무관)
        if (isIpmv(report) && isIpMonitor(report, actor)) {
            return new ReportPermissions(authoring, authoring, submitted, authoring,
                    false, false, false, false, false);
        }
        if (actor.getRole() == Role.CRA) {
            boolean author = studySite.map(StudySite::getAssignedCra)
                    .map(c -> c.getId().equals(actor.getId())).orElse(false);
            return new ReportPermissions(author && authoring, author && authoring, author && submitted,
                    author && authoring, false, false, false, false, false);
        }
        if (actor.getRole() != Role.PM || !isStudyPm(report, actor)) {
            return new ReportPermissions(false, false, false, false, false, false, false, false, false);
        }
        boolean pd = isStudyPd(report, actor);
        boolean reviewer = isReviewer(report, actor);
        boolean firstStage = !pd && (submitted || s == ReportStatus.IN_REVIEW);
        boolean myPmReview = s == ReportStatus.IN_REVIEW && reviewer;
        boolean myPdReview = s == ReportStatus.PD_REVIEW && pd;
        return new ReportPermissions(
                myPmReview || myPdReview, false, false, false,
                submitted && !pd && (report.getReviewer() == null || reviewer),
                firstStage && report.getReviewer() != null && !reviewer,
                myPmReview,
                myPmReview || myPdReview,
                myPdReview);
    }

    /** 본문·PDF 열람 전 호출 */
    @Transactional(readOnly = true)
    public void requireReadAccess(Long reportId, Long actorId) {
        requireReadAccess(getById(reportId), actorId);
    }

    /**
     * 단건 열람 가드 — 목록만 좁히면 URL 직접 입력으로 우회되므로 상세에도 건다.
     * 승인된 리포트의 본문은 범위 밖이어도 열람 가능
     */
    private void requireReadAccess(Report report, Long actorId) {
        boolean openToAll = report.getStatus() == ReportStatus.APPROVED;
        if (!openToAll && !inScope(report, actorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    /** 리뷰 기록(코멘트·이력·제출본) — 승인 후에도 원래 열람 범위 안에서만 */
    @Transactional(readOnly = true)
    public void requireReviewAccess(Long reportId, Long actorId) {
        if (!inScope(getById(reportId), actorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private boolean inScope(Report report, Long actorId) {
        if (isIpmv(report)) {
            User actor = userRepository.findById(actorId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
            return actor.getRole() == Role.ADMIN
                    || isIpMonitor(report, actor)
                    || (isStudyPm(report, actor) && report.getStatus() != ReportStatus.DRAFT);
        }
        ReportScope scope = scopeFor(actorId);
        boolean outOfStudy = scope.studyIds() != null
                && !scope.studyIds().contains(report.getStudy().getId());
        boolean notMine = scope.craId() != null
                && !scope.craId().equals(report.getCra().getId());
        boolean hiddenDraft = scope.excludeDraft() && report.getStatus() == ReportStatus.DRAFT;
        return !(outOfStudy || notMine || hiddenDraft);
    }

    @Transactional(readOnly = true)
    public Report getById(Long reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
    }

    /**
     * 리포트 상세 조회 — 연관 엔티티(study, site, coMonitor)를 JOIN FETCH로 한 번에 로드하고
     * 답변/참석자도 같은 트랜잭션 안에서 조회하여 LazyInitializationException 방지
     */
    @Transactional(readOnly = true)
    public ReportDetailData getDetailData(Long reportId, Long actorId) {
        Report report = reportRepository.findByIdWithRelations(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
        requireReadAccess(report, actorId);
        boolean reviewAccess = inScope(report, actorId);
        List<ReportAnswer> answers = answerRepository.findByReportId(reportId);
        List<ReportAttendee> attendees = attendeeRepository.findByReportId(reportId);
        List<ReportActionItem> actionItems = actionItemRepository.findByReportIdOrderByOrderIndex(reportId);
        Optional<StudySite> studySite = findStudySite(report);
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        Optional<User> pd = studyPd(report);
        Map<Long, Long> firstReportIds = actionItemRepository.findFirstReportIds(actionItems.stream()
                .map(i -> i.getSourceItem() != null ? i.getSourceItem().getId() : null).toList());
        return new ReportDetailData(report,
                studySite.map(StudySite::getPiName).orElse(null),
                studySite.map(StudySite::getSiteNo).orElse(null),
                answers, attendees, actionItems, firstReportIds, reviewAccess,
                report.getReviewer() != null ? report.getReviewer().getName() : null,
                pd.map(User::getId).orElse(null), pd.map(User::getName).orElse(null),
                permissionsFor(report, actor, studySite));
    }

    /** PI 이름과 사이트 번호는 스터디별이라 study_site 에 있음. 사이트 assign이 해제된 경우 empty */
    @Transactional(readOnly = true)
    public Optional<StudySite> findStudySite(Report report) {
        if (report.getSite() == null) return Optional.empty();   // IPMV — 사이트 없음
        return studySiteRepository.findByStudyIdAndSiteId(report.getStudy().getId(), report.getSite().getId());
    }

    public record ReportDetailData(Report report, String piName, String siteNo, List<ReportAnswer> answers,
                                   List<ReportAttendee> attendees, List<ReportActionItem> actionItems,
                                   /** 트래커 항목 id → 처음 실린 리포트 id (New / Ongoing 표시용) */
                                   Map<Long, Long> firstReportIds,
                                   /** false 면 승인본만 열람하는 사람 — 코멘트·이력은 숨김 */
                                   boolean reviewAccess,
                                   /** 세션 밖(컨트롤러)에서 지연 로딩하지 않도록 이름은 미리 꺼내 둠 */
                                   String reviewerName, Long pdId, String pdName,
                                   ReportPermissions permissions) {}

    @Transactional(readOnly = true)
    public List<ReportAnswer> getAnswers(Long reportId) {
        return answerRepository.findByReportId(reportId);
    }

    @Transactional(readOnly = true)
    public List<ReportAttendee> getAttendees(Long reportId) {
        return attendeeRepository.findByReportId(reportId);
    }

    @Transactional(readOnly = true)
    public List<ReportAttachment> getAttachments(Long reportId) {
        return attachmentRepository.findByReportId(reportId);
    }

    /** 담당자 (Site CRA)가 맞는지 확인 */
    private User requireAssignedCra(Long studyId, Long siteId) {
        StudySite studySite = studySiteRepository.findByStudyIdAndSiteIdWithSiteAndCra(studyId, siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_ASSIGNED));
        User assignedCra = studySite.getAssignedCra();
        if (assignedCra == null) {
            throw new BusinessException(ErrorCode.SITE_CRA_NOT_ASSIGNED);
        }
        return assignedCra;
    }

    /**
     * 기존 리포트에 대한 쓰기 권한 확인 (저장 · 제출 · 철회 · 삭제 · 첨부).
     * <ul>
     *   <li>ADMIN — 제한 없음 (담당 CRA 대신 작성)</li>
     *   <li>PM — 리뷰 중인 리포트를 그 단계의 리뷰어가 고칠 때만 (IN_REVIEW 는 담당 PM, PD_REVIEW 는 PD).
     *       작성 · 제출 · 철회 · 삭제는 CRA 의 일</li>
     *   <li>CRA — 담당 사이트의 리포트만. 그 밖의 역할(DM 등)은 쓰기 불가</li>
     * </ul>
     */
    private User requireWriteAccess(Report report, Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        // 역할 미지정 사용자가 통과하지 않도록 명시적으로 확인한다
        if (actor.getRole() == Role.ADMIN) {
            return actor;
        }
        // IPMV 는 작성 구간(초안·재수정·철회)을 스터디 IP Monitor 만. 리뷰 단계는 아래 PM 규칙 그대로
        if (isIpmv(report) && isIpMonitor(report, actor) && !isUnderReview(report.getStatus())) {
            return actor;
        }
        if (isIpmv(report) && actor.getRole() != Role.PM) {
            throw new BusinessException(ErrorCode.IPMV_MONITOR_ONLY);
        }
        if (actor.getRole() == Role.PM) {
            // 리뷰 단계마다 그 단계의 리뷰어만 — PM 리뷰는 담당 PM, PD 리뷰는 스터디 PD
            switch (report.getStatus()) {
                case IN_REVIEW -> {
                    if (!isReviewer(report, actor)) throw new BusinessException(ErrorCode.REVIEW_NOT_ASSIGNED_TO_YOU);
                }
                case PD_REVIEW -> {
                    if (!isStudyPd(report, actor)) throw new BusinessException(ErrorCode.REVIEW_PD_ONLY);
                }
                default -> throw new BusinessException(ErrorCode.REPORT_AUTHOR_ONLY);
            }
            return actor;
        }
        if (actor.getRole() != Role.CRA) {
            throw new BusinessException(ErrorCode.REPORT_AUTHOR_ONLY);
        }
        User assignedCra = requireAssignedCra(report.getStudy().getId(), report.getSite().getId());
        return requireAssignedCraOrManager(actor, assignedCra);
    }

    private User requireAssignedCraOrManager(Long actorId, User assignedCra) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        return requireAssignedCraOrManager(actor, assignedCra);
    }

    private User requireAssignedCraOrManager(User actor, User assignedCra) {
        if (actor.getRole() == Role.CRA && !actor.getId().equals(assignedCra.getId())) {
            throw new BusinessException(ErrorCode.NOT_ASSIGNED_CRA);
        }
        return actor;
    }

    private void saveAnswers(Report report, List<AnswerInput> answers) {
        answers.forEach(input -> {
            TemplateQuestionField field = fieldRepository.findById(input.fieldId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.QUESTION_FIELD_NOT_FOUND));
            String value = validateAnswerValue(field, input.value());
            answerRepository.findByReportIdAndFieldId(report.getId(), input.fieldId())
                    .ifPresentOrElse(
                            a -> a.updateValue(value),
                            () -> answerRepository.save(ReportAnswer.of(report, field, value))
                    );
        });
    }

    /**
     * 입력값이 입력칸의 answer_type에 맞는지 확인함.
     * 빈 값은 통과시킴 — 임시저장은 부분 입력이 정상이고, 필수 검증은 submit에서 함.
     */
    private String validateAnswerValue(TemplateQuestionField field, String value) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        switch (field.getAnswerType()) {
            case SINGLE_SELECT -> {
                if (!field.choices().contains(trimmed)) {
                    throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
                }
            }
            case MULTI_SELECT -> {
                if (!field.choices().containsAll(readJsonArray(trimmed))) {
                    throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
                }
            }
            case DATE -> {
                try {
                    LocalDate.parse(trimmed);   // API는 항상 yyyy-MM-dd
                } catch (DateTimeParseException e) {
                    throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
                }
            }
            case NUMBER -> {
                try {
                    new BigDecimal(trimmed);
                } catch (NumberFormatException e) {
                    throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
                }
            }
            case TEXT -> { /* 형식 제약 없음 */ }
            // 서식 있는 답변(HTML)은 허용한 태그·색만 남김 — 일반 텍스트는 그대로
            case TEXTAREA -> { return RichText.sanitize(trimmed); }
            // 빈 행은 버리고, 남는 행이 없으면 미입력(null) — 필수 검사에서 빠진 칸으로 잡힘
            case TABLE -> { return TableColumn.normalizeRows(field.columns(), trimmed); }
        }
        return trimmed;
    }

    private List<String> readJsonArray(String value) {
        try {
            return objectMapper.readValue(value, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
        }
    }

    /**
     * 제출 전 필수 입력칸이 모두 채워졌는지 확인.
     * 리포트는 템플릿 버전을 들고 있지 않으므로 작성 화면과 같은 방식(스터디+타입의 active 버전)으로 해석함.
     * active 템플릿이 없으면 검증할 기준이 없으므로 건너뜀.
     */
    private void requireRequiredAnswers(Report report) {
        Set<Long> answered = answerRepository.findByReportId(report.getId()).stream()
                .filter(a -> a.getValue() != null && !a.getValue().isBlank())
                .map(a -> a.getField().getId())
                .collect(Collectors.toSet());

        // 작성 시점에 고정된 템플릿 기준. 새 버전이 나와도 기준은 그대로
        List<TemplateQuestionField> missing = fieldRepository
                .findActiveByTemplateId(report.getTemplate().getId()).stream()
                .filter(TemplateQuestionField::isRequired)
                .filter(f -> !answered.contains(f.getId()))
                .toList();
        if (missing.isEmpty()) return;

        // Alert 내용을 위한 누락된 Answer 정보 collect
        String names = missing.stream()
                .limit(3)
                .map(f -> f.getQuestion().getLabel())
                .collect(Collectors.joining(", "));
        if (missing.size() > 3) {
            names += " 외 " + (missing.size() - 3) + "건";
        }
        throw new BusinessException(ErrorCode.REQUIRED_ANSWER_MISSING,
                ErrorCode.REQUIRED_ANSWER_MISSING.getMessage() + " — " + names);
    }

    private void saveAttendees(Report report, List<AttendeeInput> attendees) {
        attendeeRepository.deleteByReportId(report.getId());
        attendees.forEach(a -> attendeeRepository.save(
                ReportAttendee.of(report, a.organization(), a.name(), a.title(), a.remote())));
    }

    /**
     * 리포트에서 바로 추가한 항목(sourceItemId 가 없는 것)은 사이트 트래커에도 등록함.
     * 트래커와 연결된 항목은 이 리포트에서 고친 내용을 트래커 원본에도 반영함 — 다음 방문에 불러올 때
     * 이미 해결한 항목이 Open 으로 다시 올라오지 않도록.
     * 이 리포트에서 바뀐 항목만 반영함: 저장할 때마다 전체 목록이 오므로, 그대로 두면 오래된 리포트를
     * 다시 저장하는 것만으로 트래커의 최신 상태(다른 방문에서 해결 처리 등)를 덮어쓰게 됨.
     */
    private void saveActionItems(Report report, List<ActionItemInput> items, Long actorId) {
        Map<Long, ReportActionItem> before = new HashMap<>();
        actionItemRepository.findByReportIdOrderByOrderIndex(report.getId()).forEach(p -> {
            if (p.getSourceItem() != null) before.put(p.getSourceItem().getId(), p);
        });
        actionItemRepository.deleteByReportId(report.getId());
        int order = 0;
        for (ActionItemInput i : items) {
            SiteActionItem source = i.sourceItemId() != null
                    ? linkedTrackerItem(report, i.sourceItemId())
                    : createTrackerItem(report, i, actorId);
            ReportActionItem saved = actionItemRepository.save(ReportActionItem.of(report, i.identifiedDate(),
                    i.description(), i.interimDescription(), i.assignedTo(), i.status(), i.resolvedDate(),
                    order++, source, linkedQuestion(report, i.questionId())));
            if (i.sourceItemId() != null && !sameContent(before.get(source.getId()), saved)) {
                source.update(saved.getIdentifiedDate(), saved.getDescription(), saved.getInterimDescription(),
                        saved.getAssignedTo(), saved.getStatus(), saved.getResolvedDate());
            }
        }
    }

    /** 불러온 트래커 항목 — 이 리포트의 스터디·사이트 것이어야 함 */
    private SiteActionItem linkedTrackerItem(Report report, Long sourceItemId) {
        SiteActionItem source = siteActionItemService.getById(sourceItemId);
        if (report.getSite() == null
                || !source.getStudy().getId().equals(report.getStudy().getId())
                || !source.getSite().getId().equals(report.getSite().getId())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return source;
    }

    /** 항목을 만든 질문 — 이 리포트 템플릿의 질문이어야 함 */
    private TemplateQuestion linkedQuestion(Report report, Long questionId) {
        if (questionId == null) return null;
        TemplateQuestion q = questionRepository.findById(questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT));
        if (!q.getTemplate().getId().equals(report.getTemplate().getId())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return q;
    }

    /** 지난 저장본과 같은 내용인지 — 없으면(방금 불러온 항목) 다른 것으로 봄 */
    private static boolean sameContent(ReportActionItem prev, ReportActionItem now) {
        return prev != null
                && Objects.equals(prev.getIdentifiedDate(), now.getIdentifiedDate())
                && Objects.equals(prev.getDescription(), now.getDescription())
                && Objects.equals(prev.getInterimDescription(), now.getInterimDescription())
                && Objects.equals(prev.getAssignedTo(), now.getAssignedTo())
                && Objects.equals(prev.getStatus(), now.getStatus())
                && Objects.equals(prev.getResolvedDate(), now.getResolvedDate());
    }

    public record AttendeeInput(String organization, String name, String title, boolean remote) {}
    /** sourceItemId 가 있으면 트래커에서 가져온 사본, 없으면 리포트에서 새로 적은 것. questionId 는 질문에서 체크해 만든 항목 */
    public record ActionItemInput(Long sourceItemId, LocalDate identifiedDate, String description,
                                  String interimDescription, String assignedTo,
                                  String status, LocalDate resolvedDate, Long questionId) {}

    /** 리포트에서 새로 적은 조치 항목을 사이트 트래커에도 남김 */
    private SiteActionItem createTrackerItem(Report report, ActionItemInput i, Long actorId) {
        if (i.description() == null || i.description().isBlank()) return null;
        if (report.getSite() == null) return null;   // IPMV — 사이트 트래커가 없음, 리포트 안에만 둠
        return siteActionItemService.create(
                report.getStudy().getId(), report.getSite().getId(),
                new SiteActionItemService.ItemInput(i.identifiedDate(), i.description(),
                        i.interimDescription(), i.assignedTo(), i.status(), i.resolvedDate()),
                actorId);
    }
    /** fieldId는 template_question_field.id — 질문이 아니라 입력칸 단위로 답변이 저장됨 */
    public record AnswerInput(Long fieldId, String value) {}
}
