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

@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'PM')")
public class TemplateController {

    private final TemplateService templateService;

    @PostMapping
    public ApiResponse<TemplateResponse> createTemplate(@Valid @RequestBody CreateTemplateRequest req) {
        ReportTemplate template = templateService.createTemplate(req.studyId(), req.reportType());
        return ApiResponse.ok(TemplateResponse.from(template));
    }

    @GetMapping("/{templateId}/sections")
    public ApiResponse<List<SectionResponse>> getSections(@PathVariable Long templateId) {
        return ApiResponse.ok(templateService.getSections(templateId).stream()
                .map(SectionResponse::from).toList());
    }

    @PostMapping("/{templateId}/sections")
    public ApiResponse<SectionResponse> addSection(@PathVariable Long templateId,
                                                   @Valid @RequestBody SectionRequest req) {
        TemplateSection section = templateService.addSection(templateId, req.sectionTitle(), req.orderIndex());
        return ApiResponse.ok(SectionResponse.from(section));
    }

    @PutMapping("/sections/{sectionId}")
    public ApiResponse<SectionResponse> updateSection(@PathVariable Long sectionId,
                                                      @Valid @RequestBody SectionRequest req) {
        TemplateSection section = templateService.updateSection(sectionId, req.sectionTitle(), req.orderIndex());
        return ApiResponse.ok(SectionResponse.from(section));
    }

    @DeleteMapping("/sections/{sectionId}")
    public ApiResponse<Void> deleteSection(@PathVariable Long sectionId) {
        templateService.deleteSection(sectionId);
        return ApiResponse.ok();
    }

    @GetMapping("/{templateId}/questions")
    public ApiResponse<List<QuestionResponse>> getQuestions(@PathVariable Long templateId) {
        return ApiResponse.ok(templateService.getQuestions(templateId).stream()
                .map(QuestionResponse::from).toList());
    }

    @PostMapping("/{templateId}/questions")
    public ApiResponse<QuestionResponse> addQuestion(@PathVariable Long templateId,
                                                     @Valid @RequestBody QuestionRequest req) {
        TemplateQuestion question = templateService.addQuestion(templateId, req.sectionId(),
                req.label(), req.questionType(), req.options(), req.orderIndex());
        return ApiResponse.ok(QuestionResponse.from(question));
    }

    @PutMapping("/questions/{questionId}")
    public ApiResponse<QuestionResponse> updateQuestion(@PathVariable Long questionId,
                                                        @Valid @RequestBody QuestionRequest req) {
        TemplateQuestion question = templateService.updateQuestion(questionId, req.sectionId(),
                req.label(), req.questionType(), req.options(), req.orderIndex());
        return ApiResponse.ok(QuestionResponse.from(question));
    }

    @DeleteMapping("/questions/{questionId}")
    public ApiResponse<Void> deleteQuestion(@PathVariable Long questionId) {
        templateService.deleteQuestion(questionId);
        return ApiResponse.ok();
    }

    // --- Records ---
    public record CreateTemplateRequest(@NotNull Long studyId, @NotBlank String reportType) {}
    public record SectionRequest(@NotBlank String sectionTitle, int orderIndex) {}
    public record QuestionRequest(Long sectionId, @NotBlank String label,
                                  @NotNull QuestionType questionType, String options, int orderIndex) {}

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
                                   QuestionType questionType, String options, int orderIndex) {
        static QuestionResponse from(TemplateQuestion q) {
            return new QuestionResponse(q.getId(),
                    q.getSection() != null ? q.getSection().getId() : null,
                    q.getLabel(), q.getQuestionType(), q.getOptions(), q.getOrderIndex());
        }
    }
}
