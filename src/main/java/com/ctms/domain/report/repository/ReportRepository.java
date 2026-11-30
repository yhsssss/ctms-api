package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.Report;
import com.ctms.domain.report.entity.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Long> {

    List<Report> findByCraIdOrderByCreateDttmDesc(Long craId);

    List<Report> findByStatusOrderByCreateDttmDesc(ReportStatus status);

    boolean existsByStudyIdAndSiteIdAndReportType(Long studyId, Long siteId, String reportType);

    boolean existsByStudyIdAndSiteIdAndReportTypeNot(Long studyId, Long siteId, String reportType);

    @Query("SELECT MAX(r.versionNo) FROM Report r "
            + "WHERE r.study.id = :studyId AND r.site.id = :siteId AND r.reportType = :reportType")
    Optional<Integer> findMaxVersionNo(@Param("studyId") Long studyId, @Param("siteId") Long siteId,
                                       @Param("reportType") String reportType);

    @Query("SELECT r FROM Report r JOIN FETCH r.study JOIN FETCH r.site JOIN FETCH r.cra LEFT JOIN FETCH r.coMonitor "
         + "LEFT JOIN FETCH r.reviewer WHERE r.id = :id")
    Optional<Report> findByIdWithRelations(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE report SET update_dttm = NOW(6) WHERE id = :id", nativeQuery = true)
    void bumpUpdateDttm(@Param("id") Long id);

    List<Report> findByStudyIdAndStatus(Long studyId, ReportStatus status);

    /** Study Workspace — 사이트별 모니터링 현황 */
    @Query("SELECT r FROM Report r JOIN FETCH r.site "
         + "WHERE r.study.id = :studyId "
         + "ORDER BY r.site.id, r.reportType, r.versionNo")
    List<Report> findByStudyIdWithSite(@Param("studyId") Long studyId);

    long countByStudyIdAndStatusIn(Long studyId, java.util.Collection<ReportStatus> statuses);

    boolean existsByStudyId(Long studyId);

    boolean existsBySiteId(Long siteId);

    boolean existsByStudyIdAndSiteId(Long studyId, Long siteId);

    long countByTemplateId(Long templateId);

    /** [templateId, count] — 버전별 사용 리포트 수 */
    @Query("SELECT r.template.id, COUNT(r) FROM Report r WHERE r.study.id = :studyId GROUP BY r.template.id")
    List<Object[]> countByTemplateInStudy(@Param("studyId") Long studyId);
}
