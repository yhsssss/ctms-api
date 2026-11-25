package com.ctms.domain.user.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.user.entity.RoleMapping;
import com.ctms.domain.user.service.RoleMappingService;
import com.ctms.domain.user.service.RoleMappingService.RecalculateResult;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

/**
 * portal 역할·직함 → CTMS 역할 매핑 (2026-11-25). 표 수정은 SQL 로만 한다 — 여기서는 보기와 일괄 재계산만
 */
@RestController
@RequestMapping("/api/admin/role-mapping")
@RequiredArgsConstructor
public class RoleMappingController {

    private final RoleMappingService roleMappingService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<RoleMappingResponse>> list() {
        return ApiResponse.ok(roleMappingService.rows().stream()
                .sorted(Comparator.comparing(RoleMapping::getMatchField).thenComparing(RoleMapping::getMatchValue))
                .map(RoleMappingResponse::from)
                .toList());
    }

    /** 표를 고친 뒤 portal 사용자 전원의 자동 역할을 바로 다시 맞춘다 (관리자 지정 역할은 그대로) */
    @PostMapping("/recalculate")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<RecalculateResult> recalculate() {
        return ApiResponse.ok(roleMappingService.recalculate());
    }

    public record RoleMappingResponse(Long id, String matchField, String matchValue, String role) {
        static RoleMappingResponse from(RoleMapping m) {
            return new RoleMappingResponse(m.getId(), m.getMatchField(), m.getMatchValue(), m.getRole());
        }
    }
}
