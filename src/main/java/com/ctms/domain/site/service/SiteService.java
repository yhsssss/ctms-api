package com.ctms.domain.site.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.site.repository.SiteRepository;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SiteService {

    private final SiteRepository siteRepository;
    private final UserRepository userRepository;

    @Transactional
    public Site createSite(String siteCd, String siteName, String siteAddress,
                           String piName, Long assignedCraId) {
        Site site = Site.builder()
                .siteCd(siteCd).siteName(siteName).siteAddress(siteAddress)
                .piName(piName)
                .assignedCra(resolveUser(assignedCraId))
                .build();
        return siteRepository.save(site);
    }

    @Transactional
    public Site updateSite(Long siteId, String siteName, String siteAddress,
                           String piName, Long assignedCraId) {
        Site site = getById(siteId);
        site.update(siteName, siteAddress, piName, resolveUser(assignedCraId));
        return site;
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

    private User resolveUser(Long userId) {
        if (userId == null) return null;
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
