package com.ctms.domain.site.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.site.repository.SiteRepository;
import com.ctms.domain.study.repository.StudySiteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class SiteService {

    private static final Pattern SITE_CD_PATTERN = Pattern.compile("^[A-Z0-9-]{3,20}$");

    private final SiteRepository      siteRepository;
    private final StudySiteRepository studySiteRepository;
    private final ReportRepository    reportRepository;

    /** new Site 항상 'CANDIDATE'로 등록됨. 코드는 OFFICIAL 전환 시 부여 */
    @Transactional
    public Site createSite(String siteName, String siteAddress, String piName) {
        return siteRepository.save(Site.builder()
                .siteName(siteName)
                .siteAddress(siteAddress).piName(piName)
                .build());
    }

    /** 다음 사이트 코드 제안값 (SITE-001 형식) 추후 수정 가능 */
    @Transactional(readOnly = true)
    public String suggestNextSiteCd() {
        Integer max = siteRepository.findMaxSiteCdSequence();
        return String.format("SITE-%03d", (max == null ? 0 : max) + 1);
    }

    /** CANDIDATE → OFFICIAL 전환. siteCd 를 생략시 자동 배정함 */
    @Transactional
    public Site promote(Long siteId, String siteCd) {
        Site site = getById(siteId);
        String code = StringUtils.hasText(siteCd)
                ? siteCd.trim().toUpperCase()
                : suggestNextSiteCd();
        if (!SITE_CD_PATTERN.matcher(code).matches()) {
            throw new BusinessException(ErrorCode.SITE_CD_INVALID);
        }
        if (siteRepository.existsBySiteCdAndIdNot(code, siteId)) {
            throw new BusinessException(ErrorCode.SITE_CD_DUPLICATE);
        }
        site.promote(code);   // 이미 OFFICIAL 이면 엔티티가 거부
        return site;
    }

    @Transactional
    public Site updateSite(Long siteId, String siteName, String siteAddress, String piName) {
        Site site = getById(siteId);
        site.update(siteName, siteAddress, piName);
        return site;
    }

    @Transactional
    public Site changeStatus(Long siteId, String status) {
        Site site = getById(siteId);
        if (Site.STATUS_ACTIVE.equals(status)) {
            site.activate();
        } else if (Site.STATUS_INACTIVE.equals(status)) {
            if (studySiteRepository.existsBySiteId(siteId))
                throw new BusinessException(ErrorCode.SITE_HAS_ASSIGNED_STUDIES);
            site.inactivate();
        } else {
            throw new BusinessException(ErrorCode.SITE_STATUS_INVALID);
        }
        return site;
    }

    @Transactional
    public void deleteSite(Long siteId) {
        getById(siteId); // 존재 확인
        if (studySiteRepository.existsBySiteId(siteId))
            throw new BusinessException(ErrorCode.SITE_ASSIGNED_TO_STUDY);
        if (reportRepository.existsBySiteId(siteId))
            throw new BusinessException(ErrorCode.SITE_HAS_REPORTS);
        siteRepository.deleteById(siteId);
    }

    @Transactional(readOnly = true)
    public List<Site> getAll() {
        return siteRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Site getById(Long siteId) {
        return siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
    }
}
