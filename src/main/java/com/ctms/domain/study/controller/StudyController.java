package com.ctms.domain.study.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.entity.StudyMember;
import com.ctms.domain.study.entity.StudySite;
import com.ctms.domain.study.service.StudyService;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class StudyController {

    private final StudyService studyService;

    // ── Study CRUD ────────────────────────────────────────────────────────────

    @GetMapping
    public ApiResponse<List<StudyResponse>> getAll() {
        return ApiResponse.ok(studyService.getAll().stream().map(StudyResponse::from).toList());
    }

    @GetMapping("/{studyId}")
    public ApiResponse<StudyResponse> getOne(@PathVariable Long studyId) {
        return ApiResponse.ok(StudyResponse.from(studyService.getById(studyId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<StudyResponse> create(@Valid @RequestBody StudyRequest request) {
        Study study = studyService.createStudy(request.protocolNo(), request.title(), request.sponsor(),
                request.projectCd(), request.drug(), request.indication(), request.studyPopulation(),
                request.comments());
        return ApiResponse.ok(StudyResponse.from(study));
    }

    @PutMapping("/{studyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<StudyResponse> update(@PathVariable Long studyId,
                                             @Valid @RequestBody StudyRequest request) {
        Study study = studyService.updateStudy(studyId, request.protocolNo(), request.title(),
                request.sponsor(), request.projectCd(), request.drug(), request.indication(),
                request.studyPopulation(), request.comments());
        return ApiResponse.ok(StudyResponse.from(study));
    }

    @PatchMapping("/{studyId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<StudyResponse> toggleStatus(@PathVariable Long studyId) {
        return ApiResponse.ok(StudyResponse.from(studyService.toggleStatus(studyId)));
    }

    @DeleteMapping("/{studyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> delete(@PathVariable Long studyId) {
        studyService.deleteStudy(studyId);
        return ApiResponse.ok();
    }

    // ── Member assignment ─────────────────────────────────────────────────────

    @GetMapping("/{studyId}/members")
    public ApiResponse<List<MemberResponse>> getMembers(@PathVariable Long studyId) {
        return ApiResponse.ok(studyService.getMembers(studyId).stream().map(MemberResponse::from).toList());
    }

    @PostMapping("/{studyId}/members/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> assignMember(@PathVariable Long studyId, @PathVariable Long userId) {
        studyService.assignMember(studyId, userId);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{studyId}/members/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> removeMember(@PathVariable Long studyId, @PathVariable Long userId) {
        studyService.removeMember(studyId, userId);
        return ApiResponse.ok();
    }

    /** IP Monitor(Unblinded) 지정 — IPMV 를 작성하는 사람. 역할과 무관. userId 를 비우면 해제 */
    @PutMapping("/{studyId}/ip-monitor")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> setIpMonitor(@PathVariable Long studyId, @RequestBody PdRequest request) {
        studyService.setIpMonitor(studyId, request.userId());
        return ApiResponse.ok();
    }

    /** 스터디 PD(최종 리뷰·승인자) 지정 — PM 멤버 중 1명. userId 를 비우면 해제 */
    @PutMapping("/{studyId}/pd")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> setPd(@PathVariable Long studyId, @RequestBody PdRequest request) {
        studyService.setPd(studyId, request.userId());
        return ApiResponse.ok();
    }

    // ── Site assignment ───────────────────────────────────────────────────────

    @GetMapping("/{studyId}/sites")
    public ApiResponse<List<SiteResponse>> getAssignedSites(@PathVariable Long studyId) {
        return ApiResponse.ok(studyService.getAssignedSites(studyId).stream().map(SiteResponse::from).toList());
    }

    /** 배정 화면의 사이트 번호 입력칸 기본값 */
    @GetMapping("/{studyId}/sites/next-no")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<NextSiteNoResponse> nextSiteNo(@PathVariable Long studyId) {
        return ApiResponse.ok(new NextSiteNoResponse(studyService.suggestNextSiteNo(studyId)));
    }

    /** siteNo 를 생략하면 (PSV의 경우) 번호 없이 생성 */
    @PostMapping("/{studyId}/sites/{siteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> assignSite(@PathVariable Long studyId, @PathVariable Long siteId,
                                        @RequestBody(required = false) AssignSiteRequest request) {
        studyService.assignSite(studyId, siteId,
                request == null ? null : request.craId(),
                request == null ? null : request.siteNo());
        return ApiResponse.ok();
    }

    /** 사이트 번호 지정·변경·해제. SIV 이후 리포트가 있으면 변경·해제는 SITE_NO_LOCKED */
    @PatchMapping("/{studyId}/sites/{siteId}/site-no")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> updateSiteNo(@PathVariable Long studyId, @PathVariable Long siteId,
                                                  @Valid @RequestBody SiteNoRequest request) {
        return ApiResponse.ok(SiteResponse.from(studyService.updateSiteNo(studyId, siteId, request.siteNo())));
    }

    /** 담당 CRA 지정·교체 - craId를 생략하면 담당 해제 */
    @PatchMapping("/{studyId}/sites/{siteId}/cra")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> assignCraToSite(@PathVariable Long studyId, @PathVariable Long siteId,
                                                     @RequestBody(required = false) AssignCraRequest request) {
        Long craId = request == null ? null : request.craId();
        return ApiResponse.ok(SiteResponse.from(studyService.assignCraToSite(studyId, siteId, craId)));
    }

    @PutMapping("/{studyId}/sites/{siteId}/contacts")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> updateSiteContacts(@PathVariable Long studyId, @PathVariable Long siteId,
                                                        @Valid @RequestBody SiteContactRequest request) {
        return ApiResponse.ok(SiteResponse.from(studyService.updateSiteContacts(studyId, siteId,
                request.piName(), request.crcName(), request.crcPhone(), request.crcEmail())));
    }

    /** 사이트를 맡는 약국 — pharmacyId 를 생략하면 해제 */
    @PatchMapping("/{studyId}/sites/{siteId}/pharmacy")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<SiteResponse> setSitePharmacy(@PathVariable Long studyId, @PathVariable Long siteId,
                                                     @RequestBody(required = false) PharmacyRequest request) {
        Long pharmacyId = request == null ? null : request.pharmacyId();
        return ApiResponse.ok(SiteResponse.from(studyService.setSitePharmacy(studyId, siteId, pharmacyId)));
    }

    @DeleteMapping("/{studyId}/sites/{siteId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> unassignSite(@PathVariable Long studyId, @PathVariable Long siteId) {
        studyService.unassignSite(studyId, siteId);
        return ApiResponse.ok();
    }

    // ── Records ───────────────────────────────────────────────────────────────

    public record StudyRequest(
            @NotBlank String protocolNo, @NotBlank String title, @NotBlank String sponsor,
            String projectCd, String drug, String indication, String studyPopulation,
            String comments) {}

    public record StudyResponse(Long id, String protocolNo, String title, String sponsor,
                                String projectCd, String drug, String indication,
                                String studyPopulation, String comments, String status,
                                /** IP Monitor(Unblinded) — IPMV 작성자. 지정 전이면 null */
                                Long ipMonitorId, String ipMonitorName) {
        static StudyResponse from(Study s) {
            return new StudyResponse(s.getId(), s.getProtocolNo(), s.getTitle(), s.getSponsor(),
                    s.getProjectCd(), s.getDrug(), s.getIndication(), s.getStudyPopulation(),
                    s.getComments(), s.getStatus(),
                    s.getIpMonitor() != null ? s.getIpMonitor().getId() : null,
                    s.getIpMonitor() != null ? s.getIpMonitor().getName() : null);
        }
    }

    /**
     * 비활성 멤버도 목록에는 남긴다 (빼려면 보여야 함). isActive 로 구분 —
     * 담당 CRA 선택지에서는 프론트가 걸러야 하고, 서버도 비활성 CRA 지정은 거부한다
     */
    public record MemberResponse(Long userId, String name, String email, Role role, boolean isActive,
                                 /** 스터디 PD (스터디당 1명) */
                                 boolean isPd) {
        static MemberResponse from(StudyMember m) {
            return new MemberResponse(m.getUser().getId(), m.getUser().getName(),
                    m.getUser().getEmail(), m.getRole(), m.getUser().isActive(), m.isPd());
        }
    }

    public record AssignCraRequest(Long craId) {}

    public record PdRequest(Long userId) {}

    public record AssignSiteRequest(Long craId, String siteNo) {}

    public record SiteNoRequest(String siteNo) {}

    public record PharmacyRequest(Long pharmacyId) {}

    public record NextSiteNoResponse(String siteNo) {}

    public record SiteContactRequest(String piName, String crcName,
                                     String crcPhone, @Email String crcEmail) {}

    public record SiteResponse(Long id, String siteNo, String siteName, String siteAddress,
                               String stage, String status,
                               Long assignedCraId, String assignedCraName,
                               String piName, String crcName, String crcPhone, String crcEmail,
                               Long pharmacyId, String pharmacyName, String pharmacyAddress) {
        static SiteResponse from(StudySite ss) {
            Site s = ss.getSite();
            User cra = ss.getAssignedCra();
            Site ph = ss.getPharmacy();
            return new SiteResponse(s.getId(), ss.getSiteNo(), s.getSiteName(), s.getSiteAddress(),
                    s.getStage(), s.getStatus(),
                    cra == null ? null : cra.getId(),
                    cra == null ? null : cra.getName(),
                    ss.getPiName(), ss.getCrcName(), ss.getCrcPhone(), ss.getCrcEmail(),
                    ph == null ? null : ph.getId(),
                    ph == null ? null : ph.getSiteName(),
                    ph == null ? null : ph.getSiteAddress());
        }
    }
}
