package com.ctms.domain.template.controller;

import com.ctms.common.ApiResponse;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.questionbank.entity.QuestionBankField;
import com.ctms.domain.questionbank.service.QuestionBankService;
import com.ctms.domain.report.service.ReviewService;
import com.ctms.domain.template.entity.*;
import com.ctms.domain.template.service.TemplateService;
import com.ctms.infrastructure.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;
    private final QuestionBankService questionBankService;
    private final ReviewService reviewService;

    private TemplateResponse toResponse(ReportTemplate t) {
        return TemplateResponse.from(t, templateService.projectCd(t.getStudy().getId()),
                templateService.reportCount(t.getId()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<TemplateResponse>> getByStudy(@RequestParam Long studyId) {
        Map<Long, Long> counts = templateService.reportCountsByStudy(studyId);
        String projectCd = templateService.projectCd(studyId);
        return ApiResponse.ok(templateService.getByStudy(studyId).stream()
                .map(t -> TemplateResponse.from(t, projectCd, counts.getOrDefault(t.getId(), 0L))).toList());
    }

    /**
     * CRA가 리포트 작성 시 사용 — studyId + reportType으로 해당 템플릿의 sections+questions를 한 번에 반환
     */
    /**
     * 작성 화면용 템플릿.
     * templateId 를 주면 그 버전을 그대로 씀 — 리포트는 작성 시점 버전이 고정돼 있어
     * 그쪽을 써야 화면의 질문과 저장된 답변(field_id)이 어긋나지 않음.
     * 없으면 스터디+타입의 active 버전으로 해석함.
     */
    @GetMapping("/for-report")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<TemplateForReportResponse> getForReport(
            @RequestParam(required = false) Long templateId,
            @RequestParam(required = false) Long studyId,
            @RequestParam(required = false) String reportType) {
        ReportTemplate template = templateId != null
                ? templateService.getTemplateById(templateId)
                : templateService.getByStudyAndType(studyId, reportType);
        List<TemplateSection> sections = templateService.getSections(template.getId());
        List<TemplateQuestion> questions = templateService.getQuestions(template.getId());
        Map<Long, List<TemplateQuestionField>> fields = templateService.getFieldsByQuestions(questions);
        return ApiResponse.ok(TemplateForReportResponse.from(template, sections, questions, fields));
    }

    /** 리포트를 만들 수 있는 타입 목록. 작성자(CRA)도 봐야 하므로 권한이 넓다 */
    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<String>> getAvailableReportTypes(@RequestParam Long studyId) {
        return ApiResponse.ok(templateService.getActiveReportTypes(studyId));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<TemplateResponse> createTemplate(@Valid @RequestBody CreateTemplateRequest req,
                                                        @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireMember(req.studyId(), principal);
        ReportTemplate template = templateService.createTemplate(req.studyId(), req.reportType(), req.copyFromTemplateId());
        return ApiResponse.ok(toResponse(template));
    }

    /** 다른 스터디의 동일 reportType active 템플릿 목록 (복사 소스 선택용) */
    @GetMapping("/cross-study")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<List<CrossStudyTemplateResponse>> getCrossStudy(
            @RequestParam String reportType,
            @RequestParam Long excludeStudyId) {
        return ApiResponse.ok(
                templateService.getCrossStudyTemplates(reportType, excludeStudyId).stream()
                        .map(row -> {
                            ReportTemplate t = (ReportTemplate) row[0];
                            int count = ((Number) row[1]).intValue();
                            return new CrossStudyTemplateResponse(
                                    t.getId(),
                                    t.getStudy().getTitle(),
                                    t.getStudy().getProjectCd(),
                                    t.getVersionNo(),
                                    count);
                        }).toList());
    }

    /** 새 버전 생성. sourceTemplateId가 있으면 해당 버전의 내용을 복사 */
    @PostMapping("/{templateId}/new-version")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<TemplateResponse> createVersion(
            @PathVariable Long templateId,
            @RequestBody(required = false) NewVersionRequest req,
            @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireMemberOfTemplate(templateId, principal);
        ReportTemplate source = templateService.getTemplateById(templateId);
        Long sourceId = (req != null && req.copyFromTemplateId() != null) ? req.copyFromTemplateId() : null;
        ReportTemplate newTemplate = templateService.createVersion(
                source.getStudy().getId(), source.getReportType(), sourceId);
        return ApiResponse.ok(toResponse(newTemplate));
    }

    /** 닉네임 업데이트 */
    @PutMapping("/{templateId}/nickname")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<TemplateResponse> updateNickname(@PathVariable Long templateId,
                                                        @RequestBody NicknameRequest req,
                                                        @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireMemberOfTemplate(templateId, principal);
        return ApiResponse.ok(toResponse(templateService.updateNickname(templateId, req.nickname())));
    }

    /** 특정 버전을 active로 변경 */
    @PutMapping("/{templateId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<TemplateResponse> activateVersion(@PathVariable Long templateId,
                                                         @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireMemberOfTemplate(templateId, principal);
        return ApiResponse.ok(toResponse(templateService.activateVersion(templateId)));
    }

    /** 버전 삭제. 해당 버전으로 작성된 리포트가 있으면 409 반환 */
    @DeleteMapping("/{templateId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> deleteTemplate(@PathVariable Long templateId, @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireMemberOfTemplate(templateId, principal);
        templateService.deleteTemplate(templateId);
        return ApiResponse.ok();
    }

    /** 헤더 설정 업데이트 */
    @PatchMapping("/{templateId}/header-config")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<TemplateResponse> updateHeaderConfig(
            @PathVariable Long templateId,
            @RequestBody UpdateHeaderConfigRequest req,
            @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditable(templateId, principal);
        return ApiResponse.ok(toResponse(templateService.updateHeaderConfig(templateId, req.headerConfig())));
    }

    /** 빈 리포트로 그린 PDF — 템플릿이 문서에서 어떻게 보일지 확인용 */
    @GetMapping("/{templateId}/pdf-preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ResponseEntity<byte[]> previewPdf(@PathVariable Long templateId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"template-" + templateId + "-preview.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(reviewService.generateTemplatePreviewPdf(templateId));
    }

    @GetMapping("/{templateId}/sections")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<SectionResponse>> getSections(@PathVariable Long templateId) {
        return ApiResponse.ok(templateService.getSections(templateId).stream()
                .map(SectionResponse::from).toList());
    }

    @PostMapping("/{templateId}/sections")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<SectionResponse> addSection(@PathVariable Long templateId,
                                                   @Valid @RequestBody SectionRequest req,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditable(templateId, principal);
        TemplateSection section = templateService.addSection(templateId, req.sectionTitle(), req.orderIndex());
        return ApiResponse.ok(SectionResponse.from(section));
    }

    @PutMapping("/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<SectionResponse> updateSection(@PathVariable Long sectionId,
                                                      @Valid @RequestBody SectionRequest req,
                                                      @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditableSection(sectionId, principal);
        TemplateSection section = templateService.updateSection(sectionId, req.sectionTitle(), req.orderIndex());
        return ApiResponse.ok(SectionResponse.from(section));
    }

    @DeleteMapping("/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<Void> deleteSection(@PathVariable Long sectionId, @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditableSection(sectionId, principal);
        templateService.deleteSection(sectionId);
        return ApiResponse.ok();
    }

    @GetMapping("/{templateId}/questions")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<QuestionResponse>> getQuestions(@PathVariable Long templateId) {
        List<TemplateQuestion> questions = templateService.getQuestions(templateId);
        Map<Long, List<TemplateQuestionField>> fields = templateService.getFieldsByQuestions(questions);
        return ApiResponse.ok(questions.stream()
                .map(q -> QuestionResponse.from(q, fields.getOrDefault(q.getId(), List.of())))
                .toList());
    }

    @PostMapping("/{templateId}/questions")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<QuestionResponse> addQuestion(@PathVariable Long templateId,
                                                     @Valid @RequestBody QuestionRequest req,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditable(templateId, principal);
        TemplateQuestion question = templateService.addQuestion(
                templateId, req.sectionId(), req.label(), req.note(), req.orderIndex(), req.toFieldInputs());
        return ApiResponse.ok(QuestionResponse.from(question, templateService.getFields(question.getId())));
    }

    @PutMapping("/questions/{questionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<QuestionResponse> updateQuestion(@PathVariable Long questionId,
                                                        @Valid @RequestBody QuestionRequest req,
                                                        @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditableQuestion(questionId, principal);
        TemplateQuestion question = templateService.updateQuestion(
                questionId, req.sectionId(), req.label(), req.note(), req.orderIndex(), req.toFieldInputs());
        return ApiResponse.ok(QuestionResponse.from(question, templateService.getFields(question.getId())));
    }

    @DeleteMapping("/questions/{questionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<Void> deleteQuestion(@PathVariable Long questionId, @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditableQuestion(questionId, principal);
        templateService.deleteQuestion(questionId);
        return ApiResponse.ok();
    }

    /** Question Bank에서 선택한 항목들을 템플릿 질문으로 복사 */
    @PostMapping("/{templateId}/import-from-bank")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<QuestionResponse>> importFromBank(
            @PathVariable Long templateId,
            @RequestBody ImportFromBankRequest req,
            @AuthenticationPrincipal UserPrincipal principal) {
        templateService.requireEditable(templateId, principal);
        if (req.sectionId() != null && templateService.getSections(templateId).stream()
                .noneMatch(s -> s.getId().equals(req.sectionId()))) {
            throw new BusinessException(ErrorCode.SECTION_NOT_FOUND);
        }
        // 드롭한 섹션(없으면 섹션 밖)의 맨 뒤에 붙임
        int startOrder = (int) templateService.getQuestions(templateId).stream()
                .filter(q -> Objects.equals(q.getSection() != null ? q.getSection().getId() : null, req.sectionId()))
                .count();
        List<QuestionResponse> added = questionBankService.findByIds(req.questionBankIds()).stream()
                .map(bank -> templateService.addQuestion(
                        templateId,
                        req.sectionId(),
                        bank.getLabel(),
                        null,
                        startOrder + req.questionBankIds().indexOf(bank.getId()),
                        // 입력칸은 사본 — 이후 뱅크 항목을 고쳐도 가져간 질문은 바뀌지 않음
                        bank.getFields().stream()
                                .sorted(Comparator.comparingInt(QuestionBankField::getOrderIndex))
                                .map(f -> new TemplateService.FieldInput(null, f.getFieldLabel(),
                                        f.getAnswerType(), f.getResponse(), null, f.isRequired()))
                                .toList()))
                .map(q -> QuestionResponse.from(q, templateService.getFields(q.getId())))
                .toList();
        return ApiResponse.ok(added);
    }

    // --- Records ---
    public record ImportFromBankRequest(List<Long> questionBankIds, Long sectionId) {}
    public record NewVersionRequest(Long copyFromTemplateId) {}
    public record NicknameRequest(String nickname) {}
    public record UpdateHeaderConfigRequest(String headerConfig) {}
    public record CreateTemplateRequest(@NotNull Long studyId, @NotBlank String reportType, Long copyFromTemplateId) {}
    public record CrossStudyTemplateResponse(Long id, String studyTitle, String projectCd, int versionNo, int questionCount) {}
    /** 제목이 빈 섹션 = 제목 줄 없이 질문만 나오는 묶음 (에디터의 "No section") */
    public record SectionRequest(@NotNull String sectionTitle, int orderIndex) {}

    /**
     * 입력칸 하나. id를 넣어 보내면 기존 입력칸 수정, 빼면 신규 추가.
     * 요청에서 빠진 기존 입력칸은 소프트 삭제됨 (기존 답변 보존).
     */
    public record FieldRequest(
            Long id,
            String fieldLabel,          // 입력칸이 하나뿐이면 null
            @NotNull AnswerType answerType,
            String response,            // e.g. "Y,N,N/A" — SELECT 계열만
            List<TableColumn> tableColumns,   // TABLE 만 — 열 이름·종류·선택지. key 는 서버가 매김
            boolean isRequired) {}

    public record QuestionRequest(
            Long sectionId,
            @NotBlank String label,
            String note,
            int orderIndex,
            @NotEmpty List<@Valid FieldRequest> fields) {

        List<TemplateService.FieldInput> toFieldInputs() {
            return fields.stream()
                    .map(f -> new TemplateService.FieldInput(
                            f.id(), f.fieldLabel(), f.answerType(), f.response(), f.tableColumns(),
                            f.isRequired()))
                    .toList();
        }
    }

    public record TemplateResponse(Long id, Long studyId, String reportType, String name,
                                   int versionNo, String nickname, boolean isActive,
                                   LocalDateTime updateDttm, String headerConfig,
                                   long reportCount) {
        static TemplateResponse from(ReportTemplate t, String projectCd, long reportCount) {
            return new TemplateResponse(t.getId(), t.getStudy().getId(), t.getReportType(),
                    t.displayName(projectCd),
                    t.getVersionNo(), t.getNickname(), t.isActive(), t.getUpdateDttm(),
                    t.getHeaderConfig() != null ? t.getHeaderConfig() : TemplateService.DEFAULT_HEADER_CONFIG,
                    reportCount);
        }
    }

    public record SectionResponse(Long id, String sectionTitle, int orderIndex) {
        static SectionResponse from(TemplateSection s) {
            return new SectionResponse(s.getId(), s.getSectionTitle(), s.getOrderIndex());
        }
    }

    public record FieldResponse(Long id, String fieldLabel, AnswerType answerType,
                                String response, List<String> choices,
                                /** TABLE 만 — 그 밖에는 빈 목록 */
                                List<TableColumn> tableColumns,
                                int orderIndex, boolean isRequired) {
        static FieldResponse from(TemplateQuestionField f) {
            return new FieldResponse(
                    f.getId(), f.getFieldLabel(), f.getAnswerType(),
                    f.getResponse(), f.choices(), f.columns(),
                    f.getOrderIndex(), f.isRequired());
        }
    }

    public record QuestionResponse(Long id, Long sectionId, String label, String note,
                                   int orderIndex, List<FieldResponse> fields) {
        static QuestionResponse from(TemplateQuestion q, List<TemplateQuestionField> fields) {
            return new QuestionResponse(
                    q.getId(),
                    // 지연 프록시의 id만 읽으므로 초기화가 일어나지 않음
                    q.getSection() != null ? q.getSection().getId() : null,
                    q.getLabel(),
                    q.getNote(),
                    q.getOrderIndex(),
                    fields.stream().map(FieldResponse::from).toList());
        }
    }

    public record TemplateForReportResponse(Long templateId, String reportType,
                                            String headerConfig,
                                            List<SectionWithQuestions> sections) {
        public record SectionWithQuestions(Long id, String sectionTitle, int orderIndex,
                                           List<QuestionResponse> questions) {}

        static TemplateForReportResponse from(ReportTemplate template,
                                              List<TemplateSection> sections,
                                              List<TemplateQuestion> questions,
                                              Map<Long, List<TemplateQuestionField>> fieldsByQuestion) {
            Map<Long, List<TemplateQuestion>> bySection = questions.stream()
                    .filter(q -> q.getSection() != null)
                    .collect(Collectors.groupingBy(q -> q.getSection().getId()));

            // 섹션 없는 질문 — 에디터와 같이 맨 앞 (예전 데이터. 지금은 제목 없는 섹션으로 둠)
            List<TemplateQuestion> unsectioned = questions.stream()
                    .filter(q -> q.getSection() == null).toList();

            Function<TemplateQuestion, QuestionResponse> toResponse =
                    q -> QuestionResponse.from(q, fieldsByQuestion.getOrDefault(q.getId(), List.of()));

            List<SectionWithQuestions> sectionList = sections.stream()
                    .map(s -> new SectionWithQuestions(
                            s.getId(), s.getSectionTitle(), s.getOrderIndex(),
                            bySection.getOrDefault(s.getId(), List.of()).stream()
                                    .map(toResponse).toList()))
                    .collect(Collectors.toList());

            if (!unsectioned.isEmpty()) {
                sectionList.add(0, new SectionWithQuestions(null, null, -1,
                        unsectioned.stream().map(toResponse).toList()));
            }

            return new TemplateForReportResponse(template.getId(), template.getReportType(),
                    template.getHeaderConfig() != null ? template.getHeaderConfig() : TemplateService.DEFAULT_HEADER_CONFIG,
                    sectionList);
        }
    }
}
