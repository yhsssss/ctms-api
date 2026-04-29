package com.ctms.domain.site.repository;

import com.ctms.domain.site.entity.Site;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SiteRepository extends JpaRepository<Site, Long> {
    boolean existsBySiteCd(String siteCd);
    boolean existsBySiteCdAndIdNot(String siteCd, Long id);
}
