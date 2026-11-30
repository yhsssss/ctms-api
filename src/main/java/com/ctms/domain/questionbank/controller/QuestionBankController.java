package com.ctms.domain.questionbank.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.questionbank.entity.QuestionBank;
import com.ctms.domain.questionbank.entity.QuestionBankField;
import com.ctms.domain.questionbank.service.QuestionBankService;
import com.ctms.domain.template.entity.AnswerType;
import com.ctms.domain.template.service.TemplateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/question-bank")
@RequiredArgsConstructor
public class QuestionBankController {

    private final QuestionBankService service;

    /** 전체 목록 (관리 화면) */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<BankItemResponse>> getAll(
            @RequestParam(required = false) String reportType) {
        List<QuestionBank> items = reportType != null
                ? service.getByReportType(reportType)
                : service.getAll();
        return ApiResponse.ok(items.stream().map(BankItemResponse::from).toList());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<BankItemResponse> create(@Valid @RequestBody BankItemRequest req) {
        QuestionBank q = service.create(req.reportType(), req.sectionHint(), req.label(),
                req.orderIndex(), req.toFieldInputs());
        return ApiResponse.ok(BankItemResponse.from(q));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<BankItemResponse> update(@PathVariable Long id,
                                                @Valid @RequestBody BankItemRequest req) {
        QuestionBank q = service.update(id, req.reportType(), req.sectionHint(), req.label(),
                req.orderIndex(), req.toFieldInputs());
        return ApiResponse.ok(BankItemResponse.from(q));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }

    // --- Records ---
    public record BankFieldRequest(
            String fieldLabel,       // 입력칸이 하나뿐이면 null
            @NotNull AnswerType answerType,
            String response,         // SELECT 계열만
            boolean isRequired) {}

    public record BankItemRequest(
            String reportType,       // nullable → 공통
            String sectionHint,
            @NotBlank String label,
            int orderIndex,
            @NotEmpty List<@Valid BankFieldRequest> fields) {

        List<TemplateService.FieldInput> toFieldInputs() {
            return fields.stream()
                    .map(f -> new TemplateService.FieldInput(
                            null, f.fieldLabel(), f.answerType(), f.response(), null, f.isRequired()))
                    .toList();
        }
    }

    public record BankFieldResponse(
            Long id, String fieldLabel, AnswerType answerType, String response,
            int orderIndex, boolean isRequired) {

        static BankFieldResponse from(QuestionBankField f) {
            return new BankFieldResponse(f.getId(), f.getFieldLabel(), f.getAnswerType(),
                    f.getResponse(), f.getOrderIndex(), f.isRequired());
        }
    }

    public record BankItemResponse(
            Long id, String reportType, String sectionHint,
            String label, int orderIndex, List<BankFieldResponse> fields) {

        static BankItemResponse from(QuestionBank q) {
            return new BankItemResponse(q.getId(), q.getReportType(), q.getSectionHint(),
                    q.getLabel(), q.getOrderIndex(),
                    q.getFields().stream()
                            .sorted(Comparator.comparingInt(QuestionBankField::getOrderIndex))
                            .map(BankFieldResponse::from)
                            .toList());
        }
    }
}
