package com.ctms.domain.dashboard.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.dashboard.dto.StatusCountDto;
import com.ctms.domain.dashboard.repository.DashboardMapper;
import com.ctms.domain.report.dto.ReportSummaryDto;
import com.ctms.domain.report.entity.ReportStatus;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.report.service.ReportService;
import com.ctms.domain.site.repository.SiteActionItemRepository;
import com.ctms.domain.site.repository.SiteRepository;
import com.ctms.domain.study.repository.StudyMemberRepository;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 대시보드 — 역할마다 보이는 내용이 다름
 * 역할 분기는 전부 헤딩 클래스 안에 있음
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    /** 최근 활동에 보여줄 리포트 수 */
    private static final int RECENT_LIMIT = 5;

    private final DashboardMapper dashboardMapper;
    private final ReportService reportService;
    private final UserRepository userRepository;
    private final StudyRepository studyRepository;
    private final SiteRepository siteRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final SiteActionItemRepository siteActionItemRepository;
    private final ReportRepository reportRepository;

    /** 처리해야 할 항목. 클릭하면 href 가 가리키는 목록으로 이동한다 */
    public record Queue(String key, String label, long count, String severity, String href) {}

    /** 단순 현황 숫자 */
    public record Stat(String key, String label, long value) {}

    public record DashboardData(String role, List<Queue> actionQueues,
                                List<Stat> stats, List<ReportSummaryDto> recent) {}

    @Transactional(readOnly = true)
    public DashboardData build(Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        Role role = actor.getRole();

        // 열람 범위는 목록 API와 같은 규칙을 그대로 쓴다
        ReportService.ReportScope scope = reportService.scopeFor(actorId);

        Map<String, Long> byStatus = dashboardMapper
                .countReportsByStatus(scope.studyIds(), scope.craId(), scope.excludeDraft()).stream()
                .collect(Collectors.toMap(StatusCountDto::getStatus, StatusCountDto::getCnt));

        List<ReportSummaryDto> recent = reportService
                .search(null, null, null, null, null, actorId)
                .stream().limit(RECENT_LIMIT).toList();

        List<Queue> queues = new ArrayList<>();
        List<Stat> stats = new ArrayList<>();

        if (role == Role.CRA) {
            buildCra(actorId, byStatus, queues, stats);
        } else if (role == Role.PM) {
            buildPm(byStatus, queues, stats);
        } else if (role == Role.ADMIN) {
            buildAdmin(byStatus, queues, stats);
        } else {
            // DM 등 아직 정의되지 않은 역할 — 빈 큐 + 전체 현황만. 화면이 깨지지 않게 둔다
            stats.add(new Stat("totalReports", "Reports", total(byStatus)));
        }

        addIpmvQueues(actor, queues);
        return new DashboardData(role != null ? role.name() : null, queues, stats, recent);
    }

    /**
     * IPMV 는 pipeline·집계에 섞지 않고(IP Monitoring Reports 에서 따로) 할 일이 있을 때만 카드로 알림.
     * IP Monitor 는 역할과 무관하므로 역할별 구성과 별개로 붙임
     */
    private void addIpmvQueues(User actor, List<Queue> queues) {
        List<Long> monitored = studyRepository.findIdsByIpMonitorId(actor.getId());
        if (!monitored.isEmpty()) {
            long toFinish = reportRepository.countByStudyIdInAndReportTypeAndStatusIn(monitored, ReportService.IPMV,
                    List.of(ReportStatus.DRAFT, ReportStatus.REVISION_REQUESTED));
            if (toFinish > 0) {
                queues.add(new Queue("ipmvToFinish", "IP Monitoring reports to finish", toFinish,
                        "warn", "/reports/ipmv"));
            }
        }
        if (actor.getRole() == Role.PM) {
            List<Long> memberOf = studyMemberRepository.findStudyIdsByUserId(actor.getId());
            long toReview = memberOf.isEmpty() ? 0 : reportRepository.countByStudyIdInAndReportTypeAndStatusIn(
                    memberOf, ReportService.IPMV,
                    List.of(ReportStatus.SUBMITTED, ReportStatus.IN_REVIEW, ReportStatus.PD_REVIEW));
            if (toReview > 0) {
                queues.add(new Queue("ipmvReview", "IP Monitoring reports in review", toReview,
                        "normal", "/reports/ipmv"));
            }
        }
    }

    private void buildCra(Long actorId, Map<String, Long> byStatus,
                          List<Queue> queues, List<Stat> stats) {
        queues.add(new Queue("revision", "Revision requested", count(byStatus, "REVISION_REQUESTED"),
                "urgent", "/reports?status=REVISION_REQUESTED"));
        queues.add(new Queue("openActions", "Open action items",
                siteActionItemRepository.countOpenForCra(actorId), "warn", "/my-studies"));
        queues.add(new Queue("draft", "Drafts in progress", count(byStatus, "DRAFT"),
                "normal", "/reports?status=DRAFT"));
        queues.add(new Queue("waiting", "Waiting for review",
                count(byStatus, "SUBMITTED") + count(byStatus, "IN_REVIEW") + count(byStatus, "PD_REVIEW"),
                "normal", "/reports?status=SUBMITTED"));

        stats.add(new Stat("mySites", "Sites assigned to me",
                dashboardMapper.countSitesAssignedToCra(actorId)));
        stats.add(new Stat("myStudies", "My studies",
                studyMemberRepository.findStudyIdsByUserId(actorId).size()));
        stats.add(new Stat("approved", "Approved", count(byStatus, "APPROVED")));
    }

    private void buildPm(Map<String, Long> byStatus, List<Queue> queues, List<Stat> stats) {
        queues.add(new Queue("pending", "Pending review", count(byStatus, "SUBMITTED"),
                "urgent", "/reports?status=SUBMITTED"));
        queues.add(new Queue("inReview", "In review", count(byStatus, "IN_REVIEW"),
                "normal", "/reports?status=IN_REVIEW"));
        queues.add(new Queue("pdReview", "PD review", count(byStatus, "PD_REVIEW"),
                "normal", "/reports?status=PD_REVIEW"));
        // 아래 둘은 CRA가 막히고 나서야 드러나는 문제라 PM 화면에서 미리 보여준다
        queues.add(new Queue("noCra", "Sites without an assigned CRA",
                dashboardMapper.countSitesWithoutCra(), "warn", "/studies"));
        queues.add(new Queue("noTemplate", "Studies without an active template",
                dashboardMapper.countStudiesWithoutActiveTemplate(), "warn", "/templates"));

        // DRAFT 는 PM 집계에 잡히지 않는다 — 남이 작성 중인 초안은 PM에게 보이지 않는다
        stats.add(new Stat("revision", "Revision requested", count(byStatus, "REVISION_REQUESTED")));
        stats.add(new Stat("approved", "Approved", count(byStatus, "APPROVED")));
        stats.add(new Stat("openActions", "Open action items", siteActionItemRepository.countOpen()));
    }

    private void buildAdmin(Map<String, Long> byStatus, List<Queue> queues, List<Stat> stats) {
        // portal JIT 프로비저닝은 role = null 로 사용자를 만든다. 관리자가 지정해주지 않으면 권한이 0이다
        queues.add(new Queue("noRole", "Users without a CTMS role",
                dashboardMapper.countUsersWithoutRole(), "warn", "/users"));
        queues.add(new Queue("candidate", "Candidate sites",
                dashboardMapper.countSitesByStage("CANDIDATE"), "normal", "/sites"));
        queues.add(new Queue("pending", "Pending review", count(byStatus, "SUBMITTED"),
                "normal", "/reports?status=SUBMITTED"));

        stats.add(new Stat("studies", "Studies", studyRepository.count()));
        stats.add(new Stat("sites", "Sites", siteRepository.count()));
        stats.add(new Stat("users", "Users", userRepository.count()));
        stats.add(new Stat("totalReports", "Reports", total(byStatus)));
    }

    private static long count(Map<String, Long> byStatus, String status) {
        return byStatus.getOrDefault(status, 0L);
    }

    private static long total(Map<String, Long> byStatus) {
        return byStatus.values().stream().mapToLong(Long::longValue).sum();
    }
}
