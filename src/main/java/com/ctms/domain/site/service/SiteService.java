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

import java.util.List;

@Service
@RequiredArgsConstructor
public class SiteService {

    private final SiteRepository      siteRepository;
    private final StudySiteRepository studySiteRepository;
    private final ReportRepository    reportRepository;

    @Transactional
    public Site createSite(String siteCd, String siteName, String siteAddress, String piName) {
        if (siteRepository.existsBySiteCd(siteCd)) {
            throw new BusinessException(ErrorCode.SITE_CD_DUPLICATE);
        }
        return siteRepository.save(Site.builder()
                .siteCd(siteCd).siteName(siteName)
                .siteAddress(siteAddress).piName(piName)
                .build());
    }

    @Transactional
    public Site updateSite(Long siteId, String siteName, String siteAddress, String piName) {
        Site site = getById(siteId);
        site.update(siteName, siteAddress, piName);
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
