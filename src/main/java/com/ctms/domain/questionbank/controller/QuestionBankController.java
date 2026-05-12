package com.ctms.domain.questionbank.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.questionbank.entity.QuestionBank;
import com.ctms.domain.questionbank.service.QuestionBankService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/question-bank")
@RequiredArgsConstructor
public class QuestionBankController {

    private final QuestionBankService service;

    /** 전체 목록 (관리 화면) */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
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
                req.response(), req.isRequired(), req.orderIndex());
        return ApiResponse.ok(BankItemResponse.from(q));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<BankItemResponse> update(@PathVariable Long id,
                                                @Valid @RequestBody BankItemRequest req) {
        QuestionBank q = service.update(id, req.reportType(), req.sectionHint(), req.label(),
                req.response(), req.isRequired(), req.orderIndex());
        return ApiResponse.ok(BankItemResponse.from(q));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }

    // --- Records ---
    public record BankItemRequest(
            String reportType,       // nullable → 공통
            String sectionHint,
            @NotBlank String label,
            String response,
            boolean isRequired,
            int orderIndex) {}

    public record BankItemResponse(
            Long id, String reportType, String sectionHint,
            String label, String response, boolean isRequired, int orderIndex) {

        static BankItemResponse from(QuestionBank q) {
            return new BankItemResponse(q.getId(), q.getReportType(), q.getSectionHint(),
                    q.getLabel(), q.getResponse(), q.isRequired(), q.getOrderIndex());
        }
    }
}
