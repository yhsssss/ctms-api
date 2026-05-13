package com.ctms.domain.site.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.site.service.SiteService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sites")
@RequiredArgsConstructor
public class SiteController {

    private final SiteService siteService;

    @GetMapping
    public ApiResponse<List<SiteResponse>> getAll() {
        return ApiResponse.ok(siteService.getAll().stream().map(SiteResponse::from).toList());
    }

    @GetMapping("/{siteId}")
    public ApiResponse<SiteResponse> getOne(@PathVariable Long siteId) {
        return ApiResponse.ok(SiteResponse.from(siteService.getById(siteId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> create(@Valid @RequestBody SiteRequest request) {
        Site site = siteService.createSite(request.siteCd(), request.siteName(),
                request.siteAddress(), request.piName());
        return ApiResponse.ok(SiteResponse.from(site));
    }

    @PutMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> update(@PathVariable Long siteId,
                                            @Valid @RequestBody SiteRequest request) {
        Site site = siteService.updateSite(siteId, request.siteName(),
                request.siteAddress(), request.piName());
        return ApiResponse.ok(SiteResponse.from(site));
    }

    @DeleteMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> delete(@PathVariable Long siteId) {
        siteService.deleteSite(siteId);
        return ApiResponse.ok();
    }

    public record SiteRequest(@NotBlank String siteCd, @NotBlank String siteName,
                              String siteAddress, String piName) {}

    public record SiteResponse(Long id, String siteCd, String siteName,
                               String siteAddress, String piName, String status) {
        static SiteResponse from(Site s) {
            return new SiteResponse(s.getId(), s.getSiteCd(), s.getSiteName(),
                    s.getSiteAddress(), s.getPiName(), s.getStatus());
        }
    }
}
