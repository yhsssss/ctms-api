package com.ctms.domain.template.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.template.entity.ReportTemplate;
import com.ctms.domain.template.entity.TemplateQuestion;
import com.ctms.domain.template.entity.TemplateSection;
import com.ctms.domain.template.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TemplateService {

    private final ReportTemplateRepository templateRepository;
    private final TemplateSectionRepository sectionRepository;
    private final TemplateQuestionRepository questionRepository;
    private final StudyRepository studyRepository;

    @Transactional
    public ReportTemplate createTemplate(Long studyId, String reportType) {
        if (templateRepository.existsByStudyIdAndReportType(studyId, reportType)) {
            throw new BusinessException(ErrorCode.TEMPLATE_ALREADY_EXISTS);
        }
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
        return templateRepository.save(ReportTemplate.builder()
                .study(study).reportType(reportType).build());
    }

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

    @Transactional(readOnly = true)
    public List<ReportTemplate> getByStudy(Long studyId) {
        return templateRepository.findByStudyId(studyId);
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
        return templateRepository.findByStudyIdAndReportType(studyId, reportType)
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
