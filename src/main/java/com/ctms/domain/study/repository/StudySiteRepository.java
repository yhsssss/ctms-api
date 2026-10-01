package com.ctms.domain.study.repository;

import com.ctms.domain.study.entity.StudySite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface StudySiteRepository extends JpaRepository<StudySite, Long> {
    boolean existsByStudyIdAndSiteId(Long studyId, Long siteId);
    boolean existsByStudyId(Long studyId);
    boolean existsBySiteId(Long siteId);
    boolean existsByStudyIdAndAssignedCraId(Long studyId, Long craId);
    void deleteByStudyIdAndSiteId(Long studyId, Long siteId);
    Optional<StudySite> findByStudyIdAndSiteId(Long studyId, Long siteId);
    void deleteByStudyId(Long studyId);

    @Query("SELECT ss FROM StudySite ss JOIN FETCH ss.site s LEFT JOIN FETCH ss.assignedCra " +
           "WHERE ss.study.id = :studyId ORDER BY s.siteCd")
    List<StudySite> findByStudyIdWithSiteAndCra(Long studyId);

    @Query("SELECT ss FROM StudySite ss JOIN FETCH ss.site s LEFT JOIN FETCH ss.assignedCra " +
           "WHERE ss.study.id = :studyId AND s.id = :siteId")
    Optional<StudySite> findByStudyIdAndSiteIdWithSiteAndCra(Long studyId, Long siteId);
}
