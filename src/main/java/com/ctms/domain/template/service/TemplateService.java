package com.ctms.domain.template.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.repository.ReportAnswerRepository;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.template.entity.ReportTemplate;
import com.ctms.domain.template.entity.TemplateQuestion;
import com.ctms.domain.template.entity.TemplateSection;
import com.ctms.domain.template.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TemplateService {

    public static final String DEFAULT_HEADER_CONFIG =
        "{\"studyInfo\":{\"client\":true,\"protocolNo\":true,\"projectCd\":true,\"drug\":true,\"indication\":true,\"studyPopulation\":true}," +
        "\"siteInfo\":{\"piName\":true,\"siteName\":true,\"siteNo\":true,\"siteAddress\":true}," +
        "\"tripInfo\":{\"dateOfVisit\":true,\"typeOfVisit\":true,\"monitor\":true,\"coMonitor\":true,\"visitLocation\":true,\"visitAttendees\":true,\"sitePersonnel\":true}}";

    private final ReportTemplateRepository templateRepository;
    private final TemplateSectionRepository sectionRepository;
    private final TemplateQuestionRepository questionRepository;
    private final StudyRepository studyRepository;
    private final ReportAnswerRepository reportAnswerRepository;

    // ── Templates ────────────────────────────────────────────────────────────────

    /** 최초 버전 생성 (v1). 이미 존재하면 예외. copyFromTemplateId가 있으면 해당 템플릿의 sections+questions 복사 */
    @Transactional
    public ReportTemplate createTemplate(Long studyId, String reportType, Long copyFromTemplateId) {
        if (templateRepository.existsByStudyIdAndReportType(studyId, reportType)) {
            throw new BusinessException(ErrorCode.TEMPLATE_ALREADY_EXISTS);
        }
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
        String headerConfig = DEFAULT_HEADER_CONFIG;
        if (copyFromTemplateId != null) {
            ReportTemplate source = getTemplateById(copyFromTemplateId);
            // inherit header config from source if present
            if (source.getHeaderConfig() != null) headerConfig = source.getHeaderConfig();
        }

        ReportTemplate newTemplate = templateRepository.save(ReportTemplate.builder()
                .study(study).reportType(reportType)
                .versionNo(1).isActive(true)
                .headerConfig(headerConfig).build());

        if (copyFromTemplateId != null) {
            ReportTemplate source = getTemplateById(copyFromTemplateId);
            List<TemplateSection> sourceSections = sectionRepository.findByTemplateIdOrderByOrderIndex(source.getId());
            Map<Long, TemplateSection> sectionMap = new HashMap<>();
            for (TemplateSection s : sourceSections) {
                TemplateSection copied = sectionRepository.save(TemplateSection.builder()
                        .template(newTemplate).sectionTitle(s.getSectionTitle()).orderIndex(s.getOrderIndex()).build());
                sectionMap.put(s.getId(), copied);
            }
            List<TemplateQuestion> sourceQuestions =
                    questionRepository.findByTemplateIdAndIsDeletedFalseOrderByOrderIndex(source.getId());
            for (TemplateQuestion q : sourceQuestions) {
                TemplateSection mappedSection = q.getSection() != null ? sectionMap.get(q.getSection().getId()) : null;
                questionRepository.save(TemplateQuestion.builder()
                        .template(newTemplate).section(mappedSection).label(q.getLabel())
                        .response(q.getResponse()).orderIndex(q.getOrderIndex())
                        .isRequired(q.isRequired()).isDeleted(false).build());
            }
        }
        return newTemplate;
    }

    /**
     * 새 버전 생성.
     * sourceTemplateId가 있으면 해당 버전의 sections + questions를 복사.
     * 없으면 빈 버전으로 생성.
     * 새 버전은 자동으로 active가 되고 기존 active 버전은 비활성화.
     */
    @Transactional
    public ReportTemplate createVersion(Long studyId, String reportType, Long sourceTemplateId) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));

        int nextVersion = templateRepository.findMaxVersionNo(studyId, reportType) + 1;

        // headerConfig: copy from source if available, else default
        String headerConfig = DEFAULT_HEADER_CONFIG;
        if (sourceTemplateId != null) {
            ReportTemplate src = getTemplateById(sourceTemplateId);
            if (src.getHeaderConfig() != null) headerConfig = src.getHeaderConfig();
        }

        ReportTemplate newTemplate = templateRepository.save(ReportTemplate.builder()
                .study(study).reportType(reportType)
                .versionNo(nextVersion).isActive(false)
                .headerConfig(headerConfig).build());

        // 소스 버전 복사
        if (sourceTemplateId != null) {
            ReportTemplate source = getTemplateById(sourceTemplateId);
            List<TemplateSection> sourceSections = sectionRepository.findByTemplateIdOrderByOrderIndex(source.getId());

            // sectionId 매핑: 원본 → 복사본
            Map<Long, TemplateSection> sectionMap = new HashMap<>();
            for (TemplateSection s : sourceSections) {
                TemplateSection copied = sectionRepository.save(TemplateSection.builder()
                        .template(newTemplate)
                        .sectionTitle(s.getSectionTitle())
                        .orderIndex(s.getOrderIndex())
                        .build());
                sectionMap.put(s.getId(), copied);
            }

            List<TemplateQuestion> sourceQuestions =
                    questionRepository.findByTemplateIdAndIsDeletedFalseOrderByOrderIndex(source.getId());
            for (TemplateQuestion q : sourceQuestions) {
                TemplateSection mappedSection = q.getSection() != null
                        ? sectionMap.get(q.getSection().getId()) : null;
                questionRepository.save(TemplateQuestion.builder()
                        .template(newTemplate)
                        .section(mappedSection)
                        .label(q.getLabel())
                        .response(q.getResponse())
                        .orderIndex(q.getOrderIndex())
                        .isRequired(q.isRequired())
                        .isDeleted(false)
                        .build());
            }
        }

        return newTemplate;
    }

    /** 닉네임 업데이트 */
    @Transactional
    public ReportTemplate updateNickname(Long templateId, String nickname) {
        ReportTemplate template = getTemplateById(templateId);
        template.updateNickname(nickname);
        return template;
    }

    /** 헤더 설정 업데이트 */
    @Transactional
    public ReportTemplate updateHeaderConfig(Long templateId, String headerConfig) {
        ReportTemplate template = getTemplateById(templateId);
        template.updateHeaderConfig(headerConfig);
        return template;
    }

    /** 특정 버전을 active로 변경 (기존 active는 비활성화) */
    @Transactional
    public ReportTemplate activateVersion(Long templateId) {
        ReportTemplate target = getTemplateById(templateId);
        // 같은 study+reportType의 현재 active 버전 비활성화
        templateRepository.findByStudyIdAndReportTypeAndIsActiveTrue(
                target.getStudy().getId(), target.getReportType())
                .ifPresent(t -> { if (!t.getId().equals(templateId)) t.deactivate(); });
        target.activate();
        return target;
    }

    /**
     * 버전 삭제.
     * - 해당 버전의 질문으로 작성된 ReportAnswer가 있으면 삭제 불가.
     * - active 버전 삭제 시 남은 버전 중 가장 최신 버전을 자동 activate.
     * - 마지막 버전이면 삭제 후 해당 study+reportType 템플릿이 사라짐.
     */
    @Transactional
    public void deleteTemplate(Long templateId) {
        ReportTemplate target = getTemplateById(templateId);

        if (reportAnswerRepository.existsByTemplateId(templateId)) {
            throw new BusinessException(ErrorCode.TEMPLATE_IN_USE);
        }

        boolean wasActive = target.isActive();
        Long studyId = target.getStudy().getId();
        String reportType = target.getReportType();

        // cascade: sections + questions hard delete
        List<TemplateSection> sections = sectionRepository.findByTemplateIdOrderByOrderIndex(templateId);
        List<Long> sectionIds = sections.stream().map(TemplateSection::getId).toList();
        questionRepository.deleteAll(
                questionRepository.findByTemplateIdAndIsDeletedFalseOrderByOrderIndex(templateId));
        sectionRepository.deleteAll(sections);
        templateRepository.delete(target);

        // active 버전이었으면 → 남은 버전 중 가장 최신 버전 activate
        if (wasActive) {
            templateRepository
                    .findByStudyIdAndReportTypeOrderByVersionNoDesc(studyId, reportType)
                    .stream().findFirst()
                    .ifPresent(t -> t.activate());
        }
    }

    // ── Sections ─────────────────────────────────────────────────────────────────

    @Transactional
    public TemplateSection addSection(Long templateId, String title, int orderIndex) {
        ReportTemplate template = getTemplateById(templateId);
        return sectionRepository.save(TemplateSection.builder()
                .template(template).sectionTitle(title).orderIndex(orderIndex).build());
    }

    @Transactional
    public TemplateSection updateSection(Long sectionId, String title, int orderIndex) {
        TemplateSection section = getSectionById(sectionId);
        section.update(title, orderIndex);
        return section;
    }

    @Transactional
    public void deleteSection(Long sectionId) {
        sectionRepository.deleteById(sectionId);
    }

    // ── Questions ─────────────────────────────────────────────────────────────────

    @Transactional
    public TemplateQuestion addQuestion(Long templateId, Long sectionId, String label,
                                        String response, int orderIndex, boolean isRequired) {
        ReportTemplate template = getTemplateById(templateId);
        TemplateSection section = sectionId != null ? getSectionById(sectionId) : null;
        return questionRepository.save(TemplateQuestion.builder()
                .template(template).section(section).label(label)
                .response(response).orderIndex(orderIndex)
                .isRequired(isRequired).isDeleted(false).build());
    }

    @Transactional
    public TemplateQuestion updateQuestion(Long questionId, Long sectionId, String label,
                                           String response, int orderIndex, boolean isRequired) {
        TemplateQuestion question = getQuestionById(questionId);
        TemplateSection section = sectionId != null ? getSectionById(sectionId) : null;
        question.update(section, label, response, orderIndex, isRequired);
        return question;
    }

    @Transactional
    public void deleteQuestion(Long questionId) {
        getQuestionById(questionId).softDelete();
    }

    // ── Queries ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ReportTemplate> getByStudy(Long studyId) {
        return templateRepository.findByStudyId(studyId);
    }

    /** 다른 스터디의 동일 reportType active 템플릿 목록 (복사 소스 선택용) */
    @Transactional(readOnly = true)
    public List<Object[]> getCrossStudyTemplates(String reportType, Long excludeStudyId) {
        return templateRepository.findActiveByReportTypeExcludingStudy(reportType, excludeStudyId)
                .stream()
                .map(t -> new Object[]{t, questionRepository.countByTemplateIdAndIsDeletedFalse(t.getId())})
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReportTemplate> getVersions(Long studyId, String reportType) {
        return templateRepository.findByStudyIdAndReportTypeOrderByVersionNoDesc(studyId, reportType);
    }

    @Transactional(readOnly = true)
    public List<TemplateSection> getSections(Long templateId) {
        return sectionRepository.findByTemplateIdOrderByOrderIndex(templateId);
    }

    @Transactional(readOnly = true)
    public List<TemplateQuestion> getQuestions(Long templateId) {
        return questionRepository.findByTemplateIdAndIsDeletedFalseOrderByOrderIndex(templateId);
    }

    @Transactional(readOnly = true)
    public ReportTemplate getTemplateById(Long templateId) {
        return templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TEMPLATE_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public ReportTemplate getByStudyAndType(Long studyId, String reportType) {
        // active 버전 반환
        return templateRepository.findByStudyIdAndReportTypeAndIsActiveTrue(studyId, reportType)
                .orElseThrow(() -> new BusinessException(ErrorCode.TEMPLATE_NOT_FOUND));
    }

    private TemplateSection getSectionById(Long sectionId) {
        return sectionRepository.findById(sectionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SECTION_NOT_FOUND));
    }

    private TemplateQuestion getQuestionById(Long questionId) {
        return questionRepository.findById(questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.QUESTION_NOT_FOUND));
    }
}
