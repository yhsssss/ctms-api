package com.ctms.domain.study.controller;

import com.ctms.common.ApiResponse;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.entity.ReportStatus;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.site.repository.SiteActionItemRepository;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.repository.StudyMemberRepository;
import com.ctms.domain.study.repository.StudyRepository;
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
import java.util.Set;

/**
 * My Studies 화면의 스터디 줄 — 그 아래 사이트 줄은 /api/my-sites.
 * PM·CRA 는 자기가 멤버인 스터디만, ADMIN 은 전체를 봄.
 */
@RestController
@RequestMapping("/api/my-studies")
@RequiredArgsConstructor
public class MyStudyController {

    /** PM 이 손대야 하는 상태 */
    private static final Set<ReportStatus> PENDING =
            Set.of(ReportStatus.SUBMITTED, ReportStatus.IN_REVIEW, ReportStatus.PD_REVIEW);

    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final StudySiteRepository studySiteRepository;
    private final ReportRepository reportRepository;
    private final SiteActionItemRepository actionItemRepository;
    private final UserRepository userRepository;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PM', 'CRA')")
    @Transactional(readOnly = true)
    public ApiResponse<List<MyStudyResponse>> list(@AuthenticationPrincipal UserPrincipal principal) {
        var actor = userRepository.findById(principal.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        List<Study> studies = actor.getRole() == Role.PM || actor.getRole() == Role.CRA
                ? studyMemberRepository.findByUserIdWithStudy(principal.getId()).stream()
                        .map(m -> m.getStudy()).distinct().toList()
                : studyRepository.findAll();

        return ApiResponse.ok(studies.stream().map(study -> new MyStudyResponse(
                study.getId(), study.getProtocolNo(), study.getProjectCd(),
                study.getTitle(), study.getSponsor(), study.getStatus(),
                studySiteRepository.countByStudyId(study.getId()),
                reportRepository.countByStudyIdAndStatusInAndReportTypeNot(study.getId(), PENDING, "IPMV"),
                actionItemRepository.countOpenByStudy(study.getId()))).toList());
    }

    public record MyStudyResponse(Long studyId, String protocolNo, String projectCd,
                                  String title, String sponsor, String status,
                                  long siteCount, long pendingReports, long openActionItems) {}
}
