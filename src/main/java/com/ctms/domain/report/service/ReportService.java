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
import com.ctms.domain.template.entity.TemplateQuestion;
import com.ctms.domain.template.repository.TemplateQuestionRepository;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;
    private final ReportAnswerRepository answerRepository;
    private final ReportAttendeeRepository attendeeRepository;
    private final ReportAttachmentRepository attachmentRepository;
    private final ReportMapper reportMapper;
    private final StudyRepository studyRepository;
    private final SiteRepository siteRepository;
    private final UserRepository userRepository;
    private final TemplateQuestionRepository questionRepository;
    private final StorageService storageService;

    @Transactional
    public Report createDraft(Long studyId, Long siteId, String reportType,
                              VisitType visitType, Long craId) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
        User cra = userRepository.findById(craId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        int nextVersion = reportRepository.findMaxVersionNo(siteId, reportType).orElse(0) + 1;

        Report report = Report.builder()
                .study(study).site(site).cra(cra)
                .reportType(reportType).versionNo(nextVersion)
                .visitType(visitType)
                .status(ReportStatus.DRAFT)
                .build();
        return reportRepository.save(report);
    }

    @Transactional
    public Report saveDraft(Long reportId, LocalDate visitDate, VisitType visitType,
                            String purpose, LocalDate nextVisitDate, Long coMonitorId,
                            Map<Long, String> answers, List<AttendeeInput> attendees) {
        Report report = getById(reportId);
        User coMonitor = coMonitorId != null
                ? userRepository.findById(coMonitorId).orElse(null) : null;
        report.updateDraft(visitDate, visitType, purpose, nextVisitDate, coMonitor);
        saveAnswers(report, answers);
        saveAttendees(report, attendees);
        return report;
    }

    @Transactional
    public void submit(Long reportId) {
        getById(reportId).submit();
    }

    @Transactional
    public ReportAttachment uploadAttachment(Long reportId, MultipartFile file, Long uploaderId) {
        Report report = getById(reportId);
        User uploader = userRepository.findById(uploaderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        String path = storageService.store(file, "reports/" + reportId);
        return attachmentRepository.save(
                ReportAttachment.of(report, file.getOriginalFilename(), path, file.getContentType(), uploader));
    }

    @Transactional(readOnly = true)
    public List<ReportSummaryDto> search(Long studyId, Long siteId, String reportType,
                                         String status, Long craId) {
        return reportMapper.findReportsByCondition(studyId, siteId, reportType, status, craId);
    }

    @Transactional(readOnly = true)
    public Report getById(Long reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
    }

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

    private void saveAnswers(Report report, Map<Long, String> answers) {
        answers.forEach((questionId, value) -> {
            TemplateQuestion question = questionRepository.findById(questionId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.QUESTION_NOT_FOUND));
            answerRepository.findByReportIdAndQuestionId(report.getId(), questionId)
                    .ifPresentOrElse(
                            a -> a.updateAnswer(value),
                            () -> answerRepository.save(ReportAnswer.of(report, question, value))
                    );
        });
    }

    private void saveAttendees(Report report, List<AttendeeInput> attendees) {
        attendeeRepository.deleteByReportId(report.getId());
        attendees.forEach(a -> attendeeRepository.save(
                ReportAttendee.of(report, a.organization(), a.name(), a.title())));
    }

    public record AttendeeInput(String organization, String name, String title) {}
}
