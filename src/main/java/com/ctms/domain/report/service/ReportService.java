package com.ctms.domain.report.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.dto.ReportSummaryDto;
import com.ctms.domain.report.entity.*;
import com.ctms.domain.report.repository.*;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.site.repository.SiteRepository;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.study.entity.StudySite;
import com.ctms.domain.study.repository.StudyMemberRepository;
import com.ctms.domain.study.repository.StudySiteRepository;
import com.ctms.domain.template.entity.TemplateQuestionField;
import com.ctms.domain.template.repository.ReportTemplateRepository;
import com.ctms.domain.template.repository.TemplateQuestionFieldRepository;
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
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    /**
     * 스터디 + 사이트당 1건만 존재할 수 있는 리포트 타입.
     * PSV(사전 실사)와 SIV(개시 방문)는 사이트 생애주기에 한 번뿐인 방문이라 반복되지 않음.
     * IMV(정기 모니터링)와 COV(종료 방문)는 제한하지 않음 — IMV는 스터디 기간 내내 반복됨.
     * reportType이 아직 enum이 아니라 문자열이라 여기서 문자열 집합으로 둠.
     */
    private static final Set<String> SINGLE_PER_SITE_TYPES = Set.of("PSV", "SIV");

    private final ReportRepository reportRepository;
    private final ReportAnswerRepository answerRepository;
    private final ReportAttendeeRepository attendeeRepository;
    private final ReportHistoryRepository historyRepository;
    private final ReportAttachmentRepository attachmentRepository;
    private final ReportMapper reportMapper;
    private final StudyRepository studyRepository;
    private final StudySiteRepository studySiteRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final SiteRepository siteRepository;
    private final UserRepository userRepository;
    private final TemplateQuestionFieldRepository fieldRepository;
    private final ReportTemplateRepository templateRepository;
    private final StorageService storageService;
    private final ObjectMapper objectMapper;
    private final ReportHistoryService historyService;

    @Transactional
    public Report createDraft(Long studyId, Long siteId, String reportType,
                              VisitType visitType, Long actorId) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
        if (!site.isOfficial()) {
            throw new BusinessException(ErrorCode.SITE_NOT_OFFICIAL);
        }

        // 리포트 작성자 => 해당 스터디 - Site 담당 CRA
        User assignedCra = requireAssignedCra(studyId, siteId);
        requireAssignedCraOrManager(actorId, assignedCra);

        // 권한 확인 뒤에 검사함 — 권한 없는 사용자에게 리포트 존재 여부를 알리지 않기 위해
        if (SINGLE_PER_SITE_TYPES.contains(reportType)
                && reportRepository.existsByStudyIdAndSiteIdAndReportType(studyId, siteId, reportType)) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
        }

        int nextVersion = reportRepository.findMaxVersionNo(studyId, siteId, reportType).orElse(0) + 1;

        Report report = Report.builder()
                .study(study).site(site).cra(assignedCra)
                .reportType(reportType).versionNo(nextVersion)
                .visitType(visitType)
                .status(ReportStatus.DRAFT)
                .build();
        reportRepository.save(report);
        // report.cra 가 아니라 실제로 만든 사람을 남김 — PM이 CRA 대신 만들 수 있음
        historyService.record(report, actorId, ReportAction.CREATED, null, ReportStatus.DRAFT, null);
        return report;
    }

    @Transactional
    public Report saveDraft(Long reportId, LocalDate visitDate, LocalDate visitEndDate,
                            VisitType visitType,
                            String purpose, String visitLocation, LocalDate nextVisitDate, Long coMonitorId,
                            List<AnswerInput> answers, List<AttendeeInput> attendees, Long actorId) {
        Report report = getById(reportId);
        requireWriteAccess(report, actorId);
        if (visitEndDate != null && visitDate != null && visitEndDate.isBefore(visitDate)) {
            throw new BusinessException(ErrorCode.VISIT_DATE_RANGE_INVALID);
        }
        User coMonitor = coMonitorId != null
                ? userRepository.findById(coMonitorId).orElse(null) : null;
        report.updateDraft(visitDate, visitEndDate, visitType, purpose, visitLocation,
                nextVisitDate, coMonitor);
        saveAnswers(report, answers);
        saveAttendees(report, attendees);
        reportRepository.bumpUpdateDttm(reportId);
        return report;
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
        // 리포트가 하드 삭제라 이력도 같이 지워야 함 (FK). 삭제 자체는 감사에 남지 않음 — CLAUDE.md의 Known gap 참고
        historyRepository.deleteByReportId(reportId);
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

    @Transactional(readOnly = true)
    public List<ReportSummaryDto> search(Long studyId, Long siteId, String reportType,
                                         String status, Long craId, Long actorId) {
        return reportMapper.findReportsByCondition(
                studyId, siteId, reportType, status, craId, visibleStudyIds(actorId));
    }

    /**
     * 리포트를 열람할 수 있는 스터디 범위.
     * CRA는 자신이 study_member 인 스터디만 — 담당 사이트가 아니라 스터디 단위라,
     * 같은 스터디 안 다른 CRA의 리포트도 보인다(쓰기는 여전히 담당 사이트로만 제한).
     * ADMIN/PM은 제한 없음을 뜻하는 null 을 돌려준다.
     */
    private List<Long> visibleStudyIds(Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (actor.getRole() != Role.CRA) return null;
        return studyMemberRepository.findStudyIdsByUserId(actorId);
    }

    /** 리포트에 딸린 하위 자원(이력 등)을 읽기 전 호출 */
    @Transactional(readOnly = true)
    public void requireReadAccess(Long reportId, Long actorId) {
        requireReadAccess(getById(reportId), actorId);
    }

    /** 단건 열람 가드 — 목록만 좁히면 URL 직접 입력으로 우회되므로 상세에도 건다 */
    private void requireReadAccess(Report report, Long actorId) {
        List<Long> visible = visibleStudyIds(actorId);
        if (visible != null && !visible.contains(report.getStudy().getId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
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
        List<ReportAnswer> answers = answerRepository.findByReportId(reportId);
        List<ReportAttendee> attendees = attendeeRepository.findByReportId(reportId);
        return new ReportDetailData(report, answers, attendees);
    }

    public record ReportDetailData(Report report, List<ReportAnswer> answers, List<ReportAttendee> attendees) {}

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
     * 기존 리포트에 대한 쓰기 권한 확인
     */
    private User requireWriteAccess(Report report, Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        // ADMIN/PM 만 무제한. 역할 미지정 사용자가 통과하지 않도록 명시적으로 확인한다
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.PM) {
            return actor;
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
            case TEXT, TEXTAREA -> { /* 형식 제약 없음 */ }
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
        templateRepository
                .findByStudyIdAndReportTypeAndIsActiveTrue(report.getStudy().getId(), report.getReportType())
                .ifPresent(template -> {
                    Set<Long> answered = answerRepository.findByReportId(report.getId()).stream()
                            .filter(a -> a.getValue() != null && !a.getValue().isBlank())
                            .map(a -> a.getField().getId())
                            .collect(Collectors.toSet());
                    boolean missing = fieldRepository.findActiveByTemplateId(template.getId()).stream()
                            .filter(TemplateQuestionField::isRequired)
                            .anyMatch(f -> !answered.contains(f.getId()));
                    if (missing) {
                        throw new BusinessException(ErrorCode.REQUIRED_ANSWER_MISSING);
                    }
                });
    }

    private void saveAttendees(Report report, List<AttendeeInput> attendees) {
        attendeeRepository.deleteByReportId(report.getId());
        attendees.forEach(a -> attendeeRepository.save(
                ReportAttendee.of(report, a.organization(), a.name(), a.title())));
    }

    public record AttendeeInput(String organization, String name, String title) {}
    /** fieldId는 template_question_field.id — 질문이 아니라 입력칸 단위로 답변이 저장됨 */
    public record AnswerInput(Long fieldId, String value) {}
}
