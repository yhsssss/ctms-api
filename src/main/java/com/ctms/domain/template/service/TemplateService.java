package com.ctms.domain.template.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.repository.ReportAnswerRepository;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.repository.StudyMemberRepository;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.template.entity.AnswerType;
import com.ctms.domain.template.entity.ReportTemplate;
import com.ctms.domain.template.entity.TemplateQuestion;
import com.ctms.domain.template.entity.TableColumn;
import com.ctms.domain.template.entity.TemplateQuestionField;
import com.ctms.domain.template.entity.TemplateSection;
import com.ctms.domain.template.repository.*;
import com.ctms.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TemplateService {

    public static final String DEFAULT_HEADER_CONFIG =
        "{\"studyInfo\":{\"client\":true,\"protocolNo\":true,\"projectCd\":true,\"drug\":true,\"studyPopulation\":true}," +
        "\"siteInfo\":{\"piName\":true,\"siteName\":true,\"siteNo\":true,\"siteAddress\":true}," +
        "\"tripInfo\":{\"dateOfVisit\":true,\"typeOfVisit\":true,\"monitor\":true,\"coMonitor\":true,\"visitLocation\":true,\"visitAttendees\":true,\"sitePersonnel\":true}}";

    /**
     * PSV는 나중에 번호가 붙어도 보이지 않음 (PSV 화면/PDF).
     * IPMV 는 사이트가 아니라 약국 방문이라 사이트 정보·사이트 인원을 끔 — 장소는 Visit Location 에 직접
     */
    static String defaultHeaderConfig(String reportType) {
        if ("IPMV".equals(reportType)) {
            return DEFAULT_HEADER_CONFIG
                    .replace("\"piName\":true", "\"piName\":false")
                    .replace("\"siteName\":true", "\"siteName\":false")
                    .replace("\"siteNo\":true", "\"siteNo\":false")
                    .replace("\"siteAddress\":true", "\"siteAddress\":false")
                    .replace("\"sitePersonnel\":true", "\"sitePersonnel\":false");
        }
        return "PSV".equals(reportType)
                ? DEFAULT_HEADER_CONFIG.replace("\"siteNo\":true", "\"siteNo\":false")
                : DEFAULT_HEADER_CONFIG;
    }

    private final ReportTemplateRepository templateRepository;
    private final TemplateSectionRepository sectionRepository;
    private final TemplateQuestionRepository questionRepository;
    private final TemplateQuestionFieldRepository fieldRepository;
    private final StudyRepository studyRepository;
    private final ReportAnswerRepository reportAnswerRepository;
    private final ReportRepository reportRepository;
    private final StudyMemberRepository memberRepository;

    // ── Edit guards ──────────────────────────────────────────────────────────────

    /** ADMIN 이 아니면 스터디 멤버만 */
    @Transactional(readOnly = true)
    public void requireMember(Long studyId, UserPrincipal actor) {
        boolean admin = actor.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!admin && !memberRepository.existsByStudyIdAndUserId(studyId, actor.getId())) {
            throw new BusinessException(ErrorCode.TEMPLATE_NOT_STUDY_MEMBER);
        }
    }

    @Transactional(readOnly = true)
    public void requireMemberOfTemplate(Long templateId, UserPrincipal actor) {
        requireMember(getTemplateById(templateId).getStudy().getId(), actor);
    }

    /** 내용 수정용. 리포트는 생성 시점 버전에 고정되므로 리포트가 하나라도 쓰는 버전은 잠금 */
    @Transactional(readOnly = true)
    public void requireEditable(Long templateId, UserPrincipal actor) {
        requireMemberOfTemplate(templateId, actor);
        if (reportRepository.countByTemplateId(templateId) > 0) {
            throw new BusinessException(ErrorCode.TEMPLATE_LOCKED);
        }
    }

    @Transactional(readOnly = true)
    public void requireEditableSection(Long sectionId, UserPrincipal actor) {
        requireEditable(getSectionById(sectionId).getTemplate().getId(), actor);
    }

    @Transactional(readOnly = true)
    public void requireEditableQuestion(Long questionId, UserPrincipal actor) {
        requireEditable(getQuestionById(questionId).getTemplate().getId(), actor);
    }

    @Transactional(readOnly = true)
    public String projectCd(Long studyId) {
        return studyRepository.findById(studyId).map(Study::getProjectCd).orElse(null);
    }

    @Transactional(readOnly = true)
    public long reportCount(Long templateId) {
        return reportRepository.countByTemplateId(templateId);
    }

    /** templateId → 사용 리포트 수 */
    @Transactional(readOnly = true)
    public Map<Long, Long> reportCountsByStudy(Long studyId) {
        return reportRepository.countByTemplateInStudy(studyId).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> ((Number) r[1]).longValue()));
    }

    // ── Templates ────────────────────────────────────────────────────────────────

    /** 최초 버전 생성 (v1). 이미 존재하면 예외. copyFromTemplateId가 있으면 해당 템플릿의 sections+questions 복사 */
    @Transactional
    public ReportTemplate createTemplate(Long studyId, String reportType, Long copyFromTemplateId) {
        if (templateRepository.existsByStudyIdAndReportType(studyId, reportType)) {
            throw new BusinessException(ErrorCode.TEMPLATE_ALREADY_EXISTS);
        }
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
        String headerConfig = defaultHeaderConfig(reportType);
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
                TemplateQuestion copiedQuestion = questionRepository.save(TemplateQuestion.builder()
                        .template(newTemplate).section(mappedSection).label(q.getLabel()).note(q.getNote())
                        .orderIndex(q.getOrderIndex()).isDeleted(false).build());
                copyFields(q, copiedQuestion);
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
        String headerConfig = defaultHeaderConfig(reportType);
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
                TemplateQuestion copiedQuestion = questionRepository.save(TemplateQuestion.builder()
                        .template(newTemplate)
                        .section(mappedSection)
                        .label(q.getLabel())
                        .note(q.getNote())
                        .orderIndex(q.getOrderIndex())
                        .isDeleted(false)
                        .build());
                copyFields(q, copiedQuestion);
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

        // cascade: fields + sections + questions hard delete
        List<TemplateSection> sections = sectionRepository.findByTemplateIdOrderByOrderIndex(templateId);
        fieldRepository.deleteAll(fieldRepository.findAllByTemplateId(templateId));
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

    /** 남은 질문이 있으면 막음. 지운 질문(소프트 삭제)은 섹션 연결만 끊고 섹션을 지움 */
    @Transactional
    public void deleteSection(Long sectionId) {
        if (questionRepository.existsBySectionIdAndIsDeletedFalse(sectionId)) {
            throw new BusinessException(ErrorCode.SECTION_NOT_EMPTY);
        }
        questionRepository.detachDeletedFromSection(sectionId);
        sectionRepository.deleteById(sectionId);
    }

    // ── Questions ─────────────────────────────────────────────────────────────────

    /**
     * 질문 하나에 속한 입력칸 정의. id가 있으면 기존 입력칸 수정, null이면 새로 추가.
     * 순서는 리스트 순서를 그대로 씀.
     */
    public record FieldInput(Long id, String fieldLabel, AnswerType answerType,
                             String response, List<TableColumn> tableColumns, boolean isRequired) {}

    @Transactional
    public TemplateQuestion addQuestion(Long templateId, Long sectionId, String label, String note,
                                        int orderIndex, List<FieldInput> fields) {
        ReportTemplate template = getTemplateById(templateId);
        TemplateSection section = sectionId != null ? getSectionById(sectionId) : null;
        TemplateQuestion question = questionRepository.save(TemplateQuestion.builder()
                .template(template).section(section).label(label).note(blankToNull(note))
                .orderIndex(orderIndex).isDeleted(false).build());
        syncFields(question, fields);
        return question;
    }

    @Transactional
    public TemplateQuestion updateQuestion(Long questionId, Long sectionId, String label, String note,
                                           int orderIndex, List<FieldInput> fields) {
        TemplateQuestion question = getQuestionById(questionId);
        TemplateSection section = sectionId != null ? getSectionById(sectionId) : null;
        question.update(section, label, blankToNull(note), orderIndex);
        syncFields(question, fields);
        return question;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** 질문과 그 입력칸을 함께 소프트 삭제 — 기존 ReportAnswer의 field 참조를 보존함 */
    @Transactional
    public void deleteQuestion(Long questionId) {
        getQuestionById(questionId).softDelete();
        fieldRepository.findByQuestionIdAndIsDeletedFalseOrderByOrderIndex(questionId)
                .forEach(TemplateQuestionField::softDelete);
    }

    /**
     * 요청으로 들어온 입력칸 목록을 질문의 현재 상태에 맞춤.
     * id가 있는 것은 수정, 없는 것은 추가, 목록에서 빠진 것은 소프트 삭제.
     */
    private void syncFields(TemplateQuestion question, List<FieldInput> fields) {
        if (fields == null || fields.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);   // 질문에는 입력칸이 최소 1개 필요
        }
        List<TemplateQuestionField> existing =
                fieldRepository.findByQuestionIdAndIsDeletedFalseOrderByOrderIndex(question.getId());
        Map<Long, TemplateQuestionField> byId = existing.stream()
                .collect(Collectors.toMap(TemplateQuestionField::getId, Function.identity()));

        Set<Long> kept = new HashSet<>();
        int order = 0;
        for (FieldInput in : fields) {
            validateField(in);
            if (in.id() != null) {
                TemplateQuestionField field = byId.get(in.id());
                if (field == null) throw new BusinessException(ErrorCode.QUESTION_FIELD_NOT_FOUND);
                field.update(in.fieldLabel(), in.answerType(), in.response(), tableColumnsJson(in), order,
                        in.isRequired());
                kept.add(field.getId());
            } else {
                fieldRepository.save(TemplateQuestionField.builder()
                        .question(question)
                        .fieldLabel(in.fieldLabel())
                        .answerType(in.answerType())
                        .response(TemplateQuestionField.normalizeResponse(in.answerType(), in.response()))
                        .tableColumns(tableColumnsJson(in))
                        .orderIndex(order)
                        .isRequired(in.isRequired())
                        .isDeleted(false)
                        .build());
            }
            order++;
        }
        existing.stream()
                .filter(f -> !kept.contains(f.getId()))
                .forEach(TemplateQuestionField::softDelete);
    }

    private void validateField(FieldInput in) {
        if (in.answerType() == null) {
            throw new BusinessException(ErrorCode.ANSWER_TYPE_INVALID);
        }
        if (in.answerType().isSelect() && (in.response() == null || in.response().isBlank())) {
            throw new BusinessException(ErrorCode.SELECT_CHOICES_REQUIRED);
        }
    }

    /** TABLE 이면 열을 검사해 JSON 으로, 아니면 null */
    private static String tableColumnsJson(FieldInput in) {
        return in.answerType() == AnswerType.TABLE ? TableColumn.normalize(in.tableColumns()) : null;
    }

    /** 템플릿 복사 시 질문에 딸린 입력칸까지 같이 복사 */
    private void copyFields(TemplateQuestion source, TemplateQuestion target) {
        for (TemplateQuestionField f :
                fieldRepository.findByQuestionIdAndIsDeletedFalseOrderByOrderIndex(source.getId())) {
            fieldRepository.save(TemplateQuestionField.builder()
                    .question(target)
                    .fieldLabel(f.getFieldLabel())
                    .answerType(f.getAnswerType())
                    .response(f.getResponse())
                    .tableColumns(f.getTableColumns())
                    .orderIndex(f.getOrderIndex())
                    .isRequired(f.isRequired())
                    .isDeleted(false)
                    .build());
        }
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

    /** 이 스터디에서 active 템플릿이 있는 리포트 타입 — 리포트 생성 가능 여부 판단용 */
    @Transactional(readOnly = true)
    public List<String> getActiveReportTypes(Long studyId) {
        return templateRepository.findByStudyId(studyId).stream()
                .filter(ReportTemplate::isActive)
                .map(ReportTemplate::getReportType)
                .distinct()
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
    public List<TemplateQuestionField> getFields(Long questionId) {
        return fieldRepository.findByQuestionIdAndIsDeletedFalseOrderByOrderIndex(questionId);
    }

    /** 질문 목록의 입력칸을 questionId별로 묶어서 한 번에 — 질문당 쿼리(N+1) 방지 */
    @Transactional(readOnly = true)
    public Map<Long, List<TemplateQuestionField>> getFieldsByQuestions(List<TemplateQuestion> questions) {
        if (questions.isEmpty()) return Map.of();
        List<Long> questionIds = questions.stream().map(TemplateQuestion::getId).toList();
        return fieldRepository
                .findByQuestionIdInAndIsDeletedFalseOrderByQuestionIdAscOrderIndexAsc(questionIds)
                .stream()
                .collect(Collectors.groupingBy(f -> f.getQuestion().getId(),
                        Collectors.toCollection(ArrayList::new)));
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
