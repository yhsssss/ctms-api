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

    /** new Site 항상 'CANDIDATE'로 등록됨. 사이트 번호는 스터디에 배정할 때 study_site 에 부여 */
    @Transactional
    public Site createSite(String siteName, String siteAddress, boolean pharmacy,
                           String piName, String crcName, String crcPhone, String crcEmail) {
        return siteRepository.save(Site.builder()
                .siteName(siteName)
                .siteAddress(siteAddress)
                .pharmacy(pharmacy)
                .piName(pharmacy ? null : piName)
                .crcName(crcName)
                .crcPhone(crcPhone)
                .crcEmail(crcEmail)
                .build());
    }

    /** CANDIDATE → OFFICIAL 전환 */
    @Transactional
    public Site promote(Long siteId) {
        Site site = getById(siteId);
        site.promote();   // 이미 OFFICIAL 이면 엔티티가 거부
        return site;
    }

    /** 기본 담당자를 바꿔도 이미 배정된 스터디의 값은 그대로 둠 */
    @Transactional
    public Site updateSite(Long siteId, String siteName, String siteAddress, boolean pharmacy,
                           String piName, String crcName, String crcPhone, String crcEmail) {
        Site site = getById(siteId);
        // 사이트 ↔ 약국 전환은 아무 스터디에도 걸려 있지 않을 때만
        if (pharmacy != site.isPharmacy()) {
            if (!pharmacy && studySiteRepository.existsByPharmacyId(siteId))
                throw new BusinessException(ErrorCode.PHARMACY_IN_USE);
            if (pharmacy && studySiteRepository.existsBySiteId(siteId))
                throw new BusinessException(ErrorCode.SITE_PHARMACY_TYPE_LOCKED);
        }
        site.update(siteName, siteAddress, pharmacy);
        site.updateContacts(piName, crcName, crcPhone, crcEmail);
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
            if (studySiteRepository.existsByPharmacyId(siteId))
                throw new BusinessException(ErrorCode.PHARMACY_IN_USE);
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
        if (studySiteRepository.existsByPharmacyId(siteId))
            throw new BusinessException(ErrorCode.PHARMACY_IN_USE);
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
