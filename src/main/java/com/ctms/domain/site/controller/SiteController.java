package com.ctms.domain.site.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.site.service.SiteService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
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
        Site site = siteService.createSite(request.siteName(), request.siteAddress(), request.pharmacy(),
                request.piName(), request.crcName(), request.crcPhone(), request.crcEmail());
        return ApiResponse.ok(SiteResponse.from(site));
    }

    @PutMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> update(@PathVariable Long siteId,
                                            @Valid @RequestBody SiteRequest request) {
        Site site = siteService.updateSite(siteId, request.siteName(), request.siteAddress(), request.pharmacy(),
                request.piName(), request.crcName(), request.crcPhone(), request.crcEmail());
        return ApiResponse.ok(SiteResponse.from(site));
    }

    @PatchMapping("/{siteId}/promote")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> promote(@PathVariable Long siteId) {
        return ApiResponse.ok(SiteResponse.from(siteService.promote(siteId)));
    }

    @PatchMapping("/{siteId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> changeStatus(@PathVariable Long siteId,
                                                  @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(SiteResponse.from(siteService.changeStatus(siteId, request.status())));
    }

    @DeleteMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> delete(@PathVariable Long siteId) {
        siteService.deleteSite(siteId);
        return ApiResponse.ok();
    }

    public record SiteRequest(@NotBlank String siteName, String siteAddress, boolean pharmacy,
                              String piName, String crcName, String crcPhone, @Email String crcEmail) {}

    public record StatusRequest(@NotBlank String status) {}

    /** 스터디 밖의 사이트에는 번호가 없음 — 화면은 id 로 표시. 번호는 스터디별 응답(siteNo)에 있음 */
    public record SiteResponse(Long id, String siteName,
                               String siteAddress, String stage, String status, boolean pharmacy,
                               String piName, String crcName, String crcPhone, String crcEmail) {
        static SiteResponse from(Site s) {
            return new SiteResponse(s.getId(), s.getSiteName(),
                    s.getSiteAddress(), s.getStage(), s.getStatus(), s.isPharmacy(),
                    s.getPiName(), s.getCrcName(), s.getCrcPhone(), s.getCrcEmail());
        }
    }
}
