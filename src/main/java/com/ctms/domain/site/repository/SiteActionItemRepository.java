package com.ctms.domain.site.repository;

import com.ctms.domain.site.entity.SiteActionItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SiteActionItemRepository extends JpaRepository<SiteActionItem, Long> {

    /** 미해결이 위로, 그다음 확인일 최신순 */
    @Query("""
           SELECT i FROM SiteActionItem i
           WHERE i.study.id = :studyId AND i.site.id = :siteId
           ORDER BY CASE WHEN i.status = 'OPEN' THEN 0 ELSE 1 END,
                    i.identifiedDate DESC, i.id DESC
           """)
    List<SiteActionItem> findByScope(@Param("studyId") Long studyId, @Param("siteId") Long siteId);

    /** 대시보드용 — 이 CRA 가 담당인 사이트의 미해결 건수 */
    @Query("""
           SELECT COUNT(i) FROM SiteActionItem i
           WHERE i.status = 'OPEN'
             AND EXISTS (SELECT 1 FROM StudySite ss
                         WHERE ss.study.id = i.study.id AND ss.site.id = i.site.id
                           AND ss.assignedCra.id = :craId)
           """)
    long countOpenForCra(@Param("craId") Long craId);

    @Query("SELECT COUNT(i) FROM SiteActionItem i WHERE i.status = 'OPEN'")
    long countOpen();

    @Query("""
           SELECT COUNT(i) FROM SiteActionItem i
           WHERE i.status = 'OPEN' AND i.study.id = :studyId
           """)
    long countOpenByStudy(@Param("studyId") Long studyId);

    @Query("""
           SELECT COUNT(i) FROM SiteActionItem i
           WHERE i.status = 'OPEN' AND i.study.id = :studyId AND i.site.id = :siteId
           """)
    long countOpenByScope(@Param("studyId") Long studyId, @Param("siteId") Long siteId);

    /** Study Workspace — 사이트별 미해결 건수. [siteId, count] */
    @Query("""
           SELECT i.site.id, COUNT(i) FROM SiteActionItem i
           WHERE i.study.id = :studyId AND i.status = 'OPEN'
           GROUP BY i.site.id
           """)
    List<Object[]> countOpenByStudyGroupedBySite(@Param("studyId") Long studyId);

    /** Study Workspace — 스터디 전체 액션 아이템. 사이트명을 읽으므로 fetch join 함 */
    @Query("""
           SELECT i FROM SiteActionItem i JOIN FETCH i.site
           WHERE i.study.id = :studyId
           ORDER BY CASE WHEN i.status = 'OPEN' THEN 0 ELSE 1 END,
                    i.identifiedDate DESC, i.id DESC
           """)
    List<SiteActionItem> findByStudyId(@Param("studyId") Long studyId);
}
