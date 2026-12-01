package com.ctms.domain.site.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.site.entity.SiteActionItem;
import com.ctms.domain.site.service.SiteActionItemService;
import com.ctms.infrastructure.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/action-items")
@RequiredArgsConstructor
public class SiteActionItemController {

    private final SiteActionItemService service;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<List<ItemResponse>> list(@RequestParam Long studyId,
                                                @RequestParam Long siteId,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        List<SiteActionItem> items = service.list(studyId, siteId, principal.getId());
        Map<Long, Long> firstReportIds = service.firstReportIds(items);
        return ApiResponse.ok(items.stream()
                .map(i -> ItemResponse.from(i, firstReportIds.get(i.getId()))).toList());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<ItemResponse> create(@RequestParam Long studyId,
                                            @RequestParam Long siteId,
                                            @Valid @RequestBody ItemRequest req,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(ItemResponse.from(
                service.create(studyId, siteId, req.toInput(), principal.getId()), null));
    }

    @PutMapping("/{itemId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<ItemResponse> update(@PathVariable Long itemId,
                                            @Valid @RequestBody ItemRequest req,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        SiteActionItem item = service.update(itemId, req.toInput(), principal.getId());
        return ApiResponse.ok(ItemResponse.from(item, service.firstReportIds(List.of(item)).get(item.getId())));
    }

    @DeleteMapping("/{itemId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<Void> delete(@PathVariable Long itemId,
                                    @AuthenticationPrincipal UserPrincipal principal) {
        service.delete(itemId, principal.getId());
        return ApiResponse.ok();
    }

    // --- Records ---

    public record ItemRequest(LocalDate identifiedDate, @NotBlank String description,
                              String resolution, String assignedTo,
                              String status, LocalDate resolvedDate) {
        SiteActionItemService.ItemInput toInput() {
            return new SiteActionItemService.ItemInput(
                    identifiedDate, description, resolution, assignedTo, status, resolvedDate);
        }
    }

    /** firstReportId: 이 항목이 처음 실린 리포트 (아직 어느 리포트에도 없으면 null) */
    public record ItemResponse(Long id, String identifiedDate, String description,
                               String resolution, String assignedTo,
                               String status, String resolvedDate, Long firstReportId) {
        static ItemResponse from(SiteActionItem i, Long firstReportId) {
            return new ItemResponse(
                    i.getId(),
                    i.getIdentifiedDate() != null ? i.getIdentifiedDate().toString() : null,
                    i.getDescription(), i.getResolution(), i.getAssignedTo(),
                    i.getStatus(),
                    i.getResolvedDate() != null ? i.getResolvedDate().toString() : null,
                    firstReportId);
        }
    }
}
