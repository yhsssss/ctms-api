package com.ctms.domain.site.repository;

import com.ctms.domain.site.entity.Site;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SiteRepository extends JpaRepository<Site, Long> {
    boolean existsBySiteCd(String siteCd);
    boolean existsBySiteCdAndIdNot(String siteCd, Long id);

    /**
     * 'SITE-<숫자>' 형식 코드 중 가장 큰 일련번호 (숫자로 캐스팅)
     */
    @Query(value = "SELECT MAX(CAST(SUBSTRING(site_cd, 6) AS UNSIGNED)) FROM site "
            + "WHERE site_cd REGEXP '^SITE-[0-9]+$'", nativeQuery = true)
    Integer findMaxSiteCdSequence();
}
