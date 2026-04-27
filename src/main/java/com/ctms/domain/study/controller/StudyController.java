package com.ctms.domain.study.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.study.service.StudyService;
import com.ctms.infrastructure.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class StudyController {

    private final StudyService studyService;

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
                request.sponsor(), request.projectCd(), request.drug(),
                request.indication(), request.studyPopulation(), request.comments());
        return ApiResponse.ok(StudyResponse.from(study));
    }

    @PatchMapping("/{studyId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<StudyResponse> toggleStatus(@PathVariable Long studyId) {
        return ApiResponse.ok(StudyResponse.from(studyService.toggleStatus(studyId)));
    }

    @GetMapping("/{studyId}/cras")
    public ApiResponse<List<CraResponse>> getAssignedCras(@PathVariable Long studyId) {
        return ApiResponse.ok(studyService.getAssignedCras(studyId).stream().map(CraResponse::from).toList());
    }

    @PostMapping("/{studyId}/cras/{craId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> assignCra(@PathVariable Long studyId, @PathVariable Long craId,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        studyService.assignCra(studyId, craId, principal.getId());
        return ApiResponse.ok();
    }

    @DeleteMapping("/{studyId}/cras/{craId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PM')")
    public ApiResponse<Void> removeCra(@PathVariable Long studyId, @PathVariable Long craId) {
        studyService.removeCra(studyId, craId);
        return ApiResponse.ok();
    }

    public record CraResponse(Long id, String name, String email) {
        static CraResponse from(User u) {
            return new CraResponse(u.getId(), u.getName(), u.getEmail());
        }
    }

    public record StudyRequest(
            @NotBlank String protocolNo, @NotBlank String title, @NotBlank String sponsor,
            String projectCd, String drug, String indication, String studyPopulation,
            String comments) {}

    public record StudyResponse(Long id, String protocolNo, String title, String sponsor,
                                String projectCd, String drug, String indication,
                                String studyPopulation, String comments, String status) {
        static StudyResponse from(Study s) {
            return new StudyResponse(s.getId(), s.getProtocolNo(), s.getTitle(), s.getSponsor(),
                    s.getProjectCd(), s.getDrug(), s.getIndication(), s.getStudyPopulation(),
                    s.getComments(), s.getStatus());
        }
    }
}
