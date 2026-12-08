package com.ctms.domain.study.repository;

import com.ctms.domain.study.entity.StudySite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudySiteRepository extends JpaRepository<StudySite, Long> {
    boolean existsByStudyIdAndSiteId(Long studyId, Long siteId);
    boolean existsByStudyId(Long studyId);
    boolean existsBySiteId(Long siteId);
    boolean existsByPharmacyId(Long pharmacyId);
    boolean existsByStudyIdAndAssignedCraId(Long studyId, Long craId);
    void deleteByStudyIdAndSiteId(Long studyId, Long siteId);
    Optional<StudySite> findByStudyIdAndSiteId(Long studyId, Long siteId);
    void deleteByStudyId(Long studyId);

    @Query("SELECT ss FROM StudySite ss JOIN FETCH ss.site s LEFT JOIN FETCH ss.assignedCra LEFT JOIN FETCH ss.pharmacy " +
           "WHERE ss.study.id = :studyId ORDER BY CASE WHEN ss.siteNo IS NULL THEN 1 ELSE 0 END, ss.siteNo")
    List<StudySite> findByStudyIdWithSiteAndCra(Long studyId);

    @Query("SELECT ss FROM StudySite ss JOIN FETCH ss.site s LEFT JOIN FETCH ss.assignedCra LEFT JOIN FETCH ss.pharmacy " +
           "WHERE ss.study.id = :studyId AND s.id = :siteId")
    Optional<StudySite> findByStudyIdAndSiteIdWithSiteAndCra(Long studyId, Long siteId);

    /** 이 CRA 가 담당인 사이트 전체. 작업 공간 진입점(My Sites)에서 씀 */
    @Query("""
           SELECT ss FROM StudySite ss
           JOIN FETCH ss.site s
           JOIN FETCH ss.study st
           LEFT JOIN FETCH ss.assignedCra
           WHERE ss.assignedCra.id = :craId
           ORDER BY st.protocolNo, CASE WHEN ss.siteNo IS NULL THEN 1 ELSE 0 END, ss.siteNo
           """)
    List<StudySite> findAssignedToCra(@Param("craId") Long craId);

    /** 담당자와 무관하게 전부 — ADMIN 용 */
    @Query("""
           SELECT ss FROM StudySite ss
           JOIN FETCH ss.site s
           JOIN FETCH ss.study st
           LEFT JOIN FETCH ss.assignedCra
           ORDER BY st.protocolNo, CASE WHEN ss.siteNo IS NULL THEN 1 ELSE 0 END, ss.siteNo
           """)
    List<StudySite> findAllWithStudyAndSite();

    /** 주어진 스터디들의 사이트 전부 — PM 이 멤버인 스터디 범위 */
    @Query("""
           SELECT ss FROM StudySite ss
           JOIN FETCH ss.site s
           JOIN FETCH ss.study st
           LEFT JOIN FETCH ss.assignedCra
           WHERE st.id IN :studyIds
           ORDER BY st.protocolNo, CASE WHEN ss.siteNo IS NULL THEN 1 ELSE 0 END, ss.siteNo
           """)
    List<StudySite> findByStudyIdsWithStudyAndSite(@Param("studyIds") List<Long> studyIds);

    long countByStudyId(Long studyId);

    boolean existsByStudyIdAndSiteNo(Long studyId, String siteNo);

    @Query("SELECT ss.siteNo FROM StudySite ss WHERE ss.study.id = :studyId")
    List<String> findSiteNosByStudyId(@Param("studyId") Long studyId);
}
