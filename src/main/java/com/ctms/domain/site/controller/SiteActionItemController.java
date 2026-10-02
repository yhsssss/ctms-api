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
        return ApiResponse.ok(service.list(studyId, siteId, principal.getId()).stream()
                .map(ItemResponse::from).toList());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<ItemResponse> create(@RequestParam Long studyId,
                                            @RequestParam Long siteId,
                                            @Valid @RequestBody ItemRequest req,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(ItemResponse.from(
                service.create(studyId, siteId, req.toInput(), principal.getId())));
    }

    @PutMapping("/{itemId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    public ApiResponse<ItemResponse> update(@PathVariable Long itemId,
                                            @Valid @RequestBody ItemRequest req,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(ItemResponse.from(
                service.update(itemId, req.toInput(), principal.getId())));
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

    public record ItemResponse(Long id, String identifiedDate, String description,
                               String resolution, String assignedTo,
                               String status, String resolvedDate) {
        static ItemResponse from(SiteActionItem i) {
            return new ItemResponse(
                    i.getId(),
                    i.getIdentifiedDate() != null ? i.getIdentifiedDate().toString() : null,
                    i.getDescription(), i.getResolution(), i.getAssignedTo(),
                    i.getStatus(),
                    i.getResolvedDate() != null ? i.getResolvedDate().toString() : null);
        }
    }
}
