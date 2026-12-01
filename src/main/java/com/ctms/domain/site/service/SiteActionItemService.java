package com.ctms.domain.site.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.report.repository.ReportActionItemRepository;
import com.ctms.domain.site.entity.SiteActionItem;
import com.ctms.domain.site.repository.SiteActionItemRepository;
import com.ctms.domain.site.repository.SiteRepository;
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
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
public class SiteActionItemService {

    private final SiteActionItemRepository itemRepository;
    private final ReportActionItemRepository reportActionItemRepository;
    private final StudySiteRepository studySiteRepository;
    private final StudyRepository studyRepository;
    private final SiteRepository siteRepository;
    private final UserRepository userRepository;

    public record ItemInput(LocalDate identifiedDate, String description, String resolution,
                            String assignedTo, String status, LocalDate resolvedDate) {}

    @Transactional(readOnly = true)
    public List<SiteActionItem> list(Long studyId, Long siteId, Long actorId) {
        requireAccess(studyId, siteId, actorId);
        return itemRepository.findByScope(studyId, siteId);
    }

    /** 트래커 항목별로 처음 실린 리포트 — 리포트로 불러올 때 New / Ongoing 을 정하는 데 씀 */
    @Transactional(readOnly = true)
    public Map<Long, Long> firstReportIds(List<SiteActionItem> items) {
        return reportActionItemRepository.findFirstReportIds(items.stream().map(SiteActionItem::getId).toList());
    }

    @Transactional
    public SiteActionItem create(Long studyId, Long siteId, ItemInput in, Long actorId) {
        requireAccess(studyId, siteId, actorId);
        if (in.description() == null || in.description().isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
        return itemRepository.save(SiteActionItem.of(
                studyRepository.findById(studyId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND)),
                site, in.identifiedDate(), in.description(), in.resolution(),
                in.assignedTo(), in.status(), in.resolvedDate()));
    }

    @Transactional
    public SiteActionItem update(Long itemId, ItemInput in, Long actorId) {
        SiteActionItem item = getById(itemId);
        requireAccess(item.getStudy().getId(), item.getSite().getId(), actorId);
        item.update(in.identifiedDate(), in.description(), in.resolution(),
                in.assignedTo(), in.status(), in.resolvedDate());
        return item;
    }

    @Transactional
    public void delete(Long itemId, Long actorId) {
        SiteActionItem item = getById(itemId);
        requireAccess(item.getStudy().getId(), item.getSite().getId(), actorId);
        itemRepository.delete(item);
    }

    @Transactional(readOnly = true)
    public SiteActionItem getById(Long itemId) {
        return itemRepository.findById(itemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACTION_ITEM_NOT_FOUND));
    }

    /**
     * 리포트 쓰기 권한과 같은 규칙 — CRA 는 자기가 담당인 사이트만, PM·ADMIN 은 제한 없음.
     * 리포트에서 조치 항목을 등록할 때도 이 경로를 쓰므로 PM 도 통과해야 함.
     */
    private void requireAccess(Long studyId, Long siteId, Long actorId) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (actor.getRole() != Role.CRA) return;

        StudySite studySite = studySiteRepository.findByStudyIdAndSiteId(studyId, siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_ASSIGNED));
        if (studySite.getAssignedCra() == null
                || !studySite.getAssignedCra().getId().equals(actorId)) {
            throw new BusinessException(ErrorCode.NOT_ASSIGNED_CRA);
        }
    }
}
