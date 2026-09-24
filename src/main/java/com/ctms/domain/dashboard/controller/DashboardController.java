package com.ctms.domain.dashboard.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.dashboard.service.DashboardService;
import com.ctms.domain.report.dto.ReportSummaryDto;
import com.ctms.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /** 역할에 맞는 대시보드. 형태는 하나고 내용만 다르므로 화면은 렌더러 하나로 그린다 */
    @GetMapping
    public ApiResponse<DashboardResponse> get(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(DashboardResponse.from(dashboardService.build(principal.getId())));
    }

    public record QueueResponse(String key, String label, long count, String severity, String href) {}

    public record StatResponse(String key, String label, long value) {}

    public record DashboardResponse(String role, List<QueueResponse> actionQueues,
                                    List<StatResponse> stats, List<ReportSummaryDto> recent) {

        static DashboardResponse from(DashboardService.DashboardData d) {
            return new DashboardResponse(
                    d.role(),
                    d.actionQueues().stream()
                            .map(q -> new QueueResponse(q.key(), q.label(), q.count(), q.severity(), q.href()))
                            .toList(),
                    d.stats().stream()
                            .map(s -> new StatResponse(s.key(), s.label(), s.value()))
                            .toList(),
                    d.recent());
        }
    }
}
