package com.ctms.domain.site.repository;

import com.ctms.domain.site.entity.Site;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SiteRepository extends JpaRepository<Site, Long> {
    boolean existsBySiteCd(String siteCd);
    List<Site> findByAssignedCraId(Long craId);
}
