package com.ctms.domain.template.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.template.entity.*;
import com.ctms.domain.template.service.TemplateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<List<TemplateResponse>> getByStudy(@RequestParam Long studyId) {
        return ApiResponse.ok(templateService.getByStudy(studyId).stream()
                .map(TemplateResponse::from).toList());
    }

    /**
     * CRA가 리포트 작성 시 사용 — studyId + reportType으로 해당 템플릿의 sections+questions를 한 번에 반환
     */
    @GetMapping("/for-report")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<TemplateForReportResponse> getForReport(
            @RequestParam Long studyId, @RequestParam String reportType) {
        ReportTemplate template = templateService.getByStudyAndType(studyId, reportType);
        List<TemplateSection> sections = templateService.getSections(template.getId());
        List<com.ctms.domain.template.entity.TemplateQuestion> questions = templateService.getQuestions(template.getId());
        return ApiResponse.ok(TemplateForReportResponse.from(template, sections, questions));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<TemplateResponse> createTemplate(@Valid @RequestBody CreateTemplateRequest req) {
        ReportTemplate template = templateService.createTemplate(req.studyId(), req.reportType());
        return ApiResponse.ok(TemplateResponse.from(template));
    }

    @GetMapping("/{templateId}/sections")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<List<SectionResponse>> getSections(@PathVariable Long templateId) {
        return ApiResponse.ok(templateService.getSections(templateId).stream()
                .map(SectionResponse::from).toList());
    }

    @PostMapping("/{templateId}/sections")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SectionResponse> addSection(@PathVariable Long templateId,
                                                   @Valid @RequestBody SectionRequest req) {
        TemplateSection section = templateService.addSection(templateId, req.sectionTitle(), req.orderIndex());
        return ApiResponse.ok(SectionResponse.from(section));
    }

    @PutMapping("/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SectionResponse> updateSection(@PathVariable Long sectionId,
                                                      @Valid @RequestBody SectionRequest req) {
        TemplateSection section = templateService.updateSection(sectionId, req.sectionTitle(), req.orderIndex());
        return ApiResponse.ok(SectionResponse.from(section));
    }

    @DeleteMapping("/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> deleteSection(@PathVariable Long sectionId) {
        templateService.deleteSection(sectionId);
        return ApiResponse.ok();
    }

    @GetMapping("/{templateId}/questions")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<List<QuestionResponse>> getQuestions(@PathVariable Long templateId) {
        return ApiResponse.ok(templateService.getQuestions(templateId).stream()
                .map(QuestionResponse::from).toList());
    }

    @PostMapping("/{templateId}/questions")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<QuestionResponse> addQuestion(@PathVariable Long templateId,
                                                     @Valid @RequestBody QuestionRequest req) {
        TemplateQuestion question = templateService.addQuestion(
                templateId, req.sectionId(), req.label(), req.response(), req.orderIndex(), req.isRequired());
        return ApiResponse.ok(QuestionResponse.from(question));
    }

    @PutMapping("/questions/{questionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<QuestionResponse> updateQuestion(@PathVariable Long questionId,
                                                        @Valid @RequestBody QuestionRequest req) {
        TemplateQuestion question = templateService.updateQuestion(
                questionId, req.sectionId(), req.label(), req.response(), req.orderIndex(), req.isRequired());
        return ApiResponse.ok(QuestionResponse.from(question));
    }

    @DeleteMapping("/questions/{questionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> deleteQuestion(@PathVariable Long questionId) {
        templateService.deleteQuestion(questionId);
        return ApiResponse.ok();
    }

    // --- Records ---
    public record CreateTemplateRequest(@NotNull Long studyId, @NotBlank String reportType) {}
    public record SectionRequest(@NotBlank String sectionTitle, int orderIndex) {}

    public record QuestionRequest(
            Long sectionId,
            @NotBlank String label,
            String response,        // e.g. "Y,N,N/A" — null이면 자유텍스트
            int orderIndex,
            boolean isRequired) {}

    public record TemplateResponse(Long id, Long studyId, String reportType) {
        static TemplateResponse from(ReportTemplate t) {
            return new TemplateResponse(t.getId(), t.getStudy().getId(), t.getReportType());
        }
    }

    public record SectionResponse(Long id, String sectionTitle, int orderIndex) {
        static SectionResponse from(TemplateSection s) {
            return new SectionResponse(s.getId(), s.getSectionTitle(), s.getOrderIndex());
        }
    }

    public record QuestionResponse(Long id, Long sectionId, String label,
                                   String response, int orderIndex, boolean isRequired) {
        static QuestionResponse from(TemplateQuestion q) {
            return new QuestionResponse(
                    q.getId(),
                    q.getSection() != null ? q.getSection().getId() : null,
                    q.getLabel(),
                    q.getResponse(),
                    q.getOrderIndex(),
                    q.isRequired());
        }
    }

    public record TemplateForReportResponse(Long templateId, String reportType,
                                            List<SectionWithQuestions> sections) {
        public record SectionWithQuestions(Long id, String sectionTitle, int orderIndex,
                                           List<QuestionResponse> questions) {}

        static TemplateForReportResponse from(ReportTemplate template,
                                              List<TemplateSection> sections,
                                              List<TemplateQuestion> questions) {
            Map<Long, List<TemplateQuestion>> bySection = questions.stream()
                    .filter(q -> q.getSection() != null)
                    .collect(Collectors.groupingBy(q -> q.getSection().getId()));

            // questions without a section (sectionId null) — put them in a virtual section at the end
            List<TemplateQuestion> unsectioned = questions.stream()
                    .filter(q -> q.getSection() == null).toList();

            List<SectionWithQuestions> sectionList = sections.stream()
                    .map(s -> new SectionWithQuestions(
                            s.getId(), s.getSectionTitle(), s.getOrderIndex(),
                            bySection.getOrDefault(s.getId(), List.of()).stream()
                                    .map(QuestionResponse::from).toList()))
                    .collect(Collectors.toList());

            // Append unsectioned questions as a synthetic section (id=null)
            if (!unsectioned.isEmpty()) {
                sectionList.add(new SectionWithQuestions(null, null, -1,
                        unsectioned.stream().map(QuestionResponse::from).toList()));
            }

            return new TemplateForReportResponse(template.getId(), template.getReportType(), sectionList);
        }
    }
}
