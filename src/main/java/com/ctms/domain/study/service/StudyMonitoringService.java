package com.ctms.domain.study.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.entity.Report;
import com.ctms.domain.report.entity.ReportAction;
import com.ctms.domain.report.entity.ReportStatus;
import com.ctms.domain.report.repository.ReportHistoryRepository;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.site.entity.SiteActionItem;
import com.ctms.domain.site.repository.SiteActionItemRepository;
import com.ctms.domain.study.entity.StudySite;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.study.repository.StudySiteRepository;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PM 용 Study Workspace 집계
 */
@Service
@RequiredArgsConstructor
public class StudyMonitoringService {

    private final StudyRepository studyRepository;
    private final StudySiteRepository studySiteRepository;
    private final ReportRepository reportRepository;
    private final ReportHistoryRepository historyRepository;
    private final SiteActionItemRepository actionItemRepository;
    private final UserRepository userRepository;

    /** 한 리포트의 모니터링 지표 */
    public record ReportBrief(Long id, String reportType, Integer versionNo, String status,
                              LocalDate visitDate, LocalDateTime submittedAt,
                              LocalDateTime approvedAt, long revisionCount) {}

    public record SiteMonitoring(Long siteId, String siteNo, String siteName, String stage,
                                 Long assignedCraId, String assignedCraName,
                                 long openActionItems, List<ReportBrief> reports) {}

    @Transactional(readOnly = true)
    public List<SiteMonitoring> monitoring(Long studyId, Long actorId) {
        requireManager(studyId, actorId);

        Map<Long, Long> revisions = toCountMap(historyRepository.countByStudyAndAction(studyId, ReportAction.REVISION_REQUESTED));
        Map<Long, Long> openItems = toCountMap(actionItemRepository.countOpenByStudyGroupedBySite(studyId));

        Map<Long, List<ReportBrief>> bySite = new HashMap<>();
        for (Report r : reportRepository.findByStudyIdWithSite(studyId)) {
            // DRAFT 는 제외함 — 제출 전 리포트는 모니터링 현황에 올리지 않음
            if (r.getStatus() == ReportStatus.DRAFT) continue;
            bySite.computeIfAbsent(r.getSite().getId(), k -> new ArrayList<>())
                    .add(new ReportBrief(
                            r.getId(), r.getReportType(), r.getVersionNo(), r.getStatus().name(),
                            r.getVisitDate(), r.getSubmittedAt(), r.getApprovedAt(),
                            revisions.getOrDefault(r.getId(), 0L)));
        }

        List<SiteMonitoring> result = new ArrayList<>();
        for (StudySite ss : studySiteRepository.findByStudyIdWithSiteAndCra(studyId)) {
            User cra = ss.getAssignedCra();
            result.add(new SiteMonitoring(
                    ss.getSite().getId(), ss.getSiteNo(), ss.getSite().getSiteName(),
                    ss.getSite().getStage(),
                    cra != null ? cra.getId() : null,
                    cra != null ? cra.getName() : null,
                    openItems.getOrDefault(ss.getSite().getId(), 0L),
                    bySite.getOrDefault(ss.getSite().getId(), List.of())));
        }
        return result;
    }

    /** 항목 + 그 사이트의 스터디 내 번호. 배정이 해제된 사이트면 siteNo 는 null */
    public record StudyActionItem(SiteActionItem item, String siteNo) {}

    /** 스터디 전체 Action Item 항목들 */
    @Transactional(readOnly = true)
    public List<StudyActionItem> actionItems(Long studyId, Long actorId) {
        requireManager(studyId, actorId);
        Map<Long, String> siteNos = new HashMap<>();
        for (StudySite ss : studySiteRepository.findByStudyIdWithSiteAndCra(studyId)) {
            siteNos.put(ss.getSite().getId(), ss.getSiteNo());
        }
        return actionItemRepository.findByStudyId(studyId).stream()
                .map(i -> new StudyActionItem(i, siteNos.get(i.getSite().getId())))
                .toList();
    }

    private void requireManager(Long studyId, Long actorId) {
        if (!studyRepository.existsById(studyId)) {
            throw new BusinessException(ErrorCode.STUDY_NOT_FOUND);
        }
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (actor.getRole() != Role.PM && actor.getRole() != Role.ADMIN) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private static Map<Long, Long> toCountMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }
}
