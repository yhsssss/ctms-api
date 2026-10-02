package com.ctms.domain.site.controller;

import com.ctms.common.ApiResponse;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.site.repository.SiteActionItemRepository;
import com.ctms.domain.study.entity.StudySite;
import com.ctms.domain.study.repository.StudySiteRepository;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.repository.UserRepository;
import com.ctms.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 사이트 작업 공간의 진입점.
 * CRA 는 자기가 담당인 사이트만, ADMIN 은 전체를 봄.
 */
@RestController
@RequestMapping("/api/my-sites")
@RequiredArgsConstructor
public class MySiteController {

    private final StudySiteRepository studySiteRepository;
    private final SiteActionItemRepository actionItemRepository;
    private final UserRepository userRepository;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CRA')")
    @Transactional(readOnly = true)
    public ApiResponse<List<MySiteResponse>> list(@AuthenticationPrincipal UserPrincipal principal) {
        var actor = userRepository.findById(principal.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        List<StudySite> rows = actor.getRole() == Role.CRA
                ? studySiteRepository.findAssignedToCra(principal.getId())
                : studySiteRepository.findAllWithStudyAndSite();

        return ApiResponse.ok(rows.stream()
                .map(ss -> MySiteResponse.from(ss,
                        actionItemRepository.countOpenByScope(
                                ss.getStudy().getId(), ss.getSite().getId())))
                .toList());
    }

    public record MySiteResponse(Long studyId, String studyTitle, String protocolNo,
                                 Long siteId, String siteName, String siteCd,
                                 String stage, String status,
                                 String assignedCraName, long openActionItems) {
        static MySiteResponse from(StudySite ss, long openActionItems) {
            return new MySiteResponse(
                    ss.getStudy().getId(), ss.getStudy().getTitle(), ss.getStudy().getProtocolNo(),
                    ss.getSite().getId(), ss.getSite().getSiteName(), ss.getSite().getSiteCd(),
                    ss.getSite().getStage(), ss.getSite().getStatus(),
                    ss.getAssignedCra() != null ? ss.getAssignedCra().getName() : null,
                    openActionItems);
        }
    }
}
