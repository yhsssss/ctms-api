package com.ctms.domain.study.repository;

import com.ctms.domain.site.entity.Site;
import com.ctms.domain.study.entity.StudySite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StudySiteRepository extends JpaRepository<StudySite, Long> {
    boolean existsByStudyIdAndSiteId(Long studyId, Long siteId);
    boolean existsByStudyId(Long studyId);
    boolean existsBySiteId(Long siteId);
    void deleteByStudyIdAndSiteId(Long studyId, Long siteId);
    void deleteByStudyId(Long studyId);

    @Query("SELECT ss.site FROM StudySite ss WHERE ss.study.id = :studyId ORDER BY ss.site.siteCd")
    List<Site> findSitesByStudyId(Long studyId);
}
