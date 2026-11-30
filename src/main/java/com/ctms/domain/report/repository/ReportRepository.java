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

    /** IPMV 처럼 사이트가 없는 리포트의 회차 — 스터디별로 셈 */
    @Query("SELECT MAX(r.versionNo) FROM Report r WHERE r.study.id = :studyId AND r.reportType = :reportType")
    Optional<Integer> findMaxVersionNoOfStudy(@Param("studyId") Long studyId, @Param("reportType") String reportType);

    /** 대시보드의 IPMV 대기 카드 — 여러 스터디의 특정 타입·상태 수 */
    long countByStudyIdInAndReportTypeAndStatusIn(java.util.Collection<Long> studyIds, String reportType,
                                                  java.util.Collection<ReportStatus> statuses);

    /** My Studies 의 리뷰 대기 수 — 사이트 리포트만 (IPMV 는 따로 관리) */
    long countByStudyIdAndStatusInAndReportTypeNot(Long studyId, java.util.Collection<ReportStatus> statuses,
                                                    String reportType);

    @Query("SELECT MAX(r.versionNo) FROM Report r "
            + "WHERE r.study.id = :studyId AND r.site.id = :siteId AND r.reportType = :reportType")
    Optional<Integer> findMaxVersionNo(@Param("studyId") Long studyId, @Param("siteId") Long siteId,
                                       @Param("reportType") String reportType);

    // IPMV 는 사이트가 없으므로 LEFT — inner 로 묶으면 IPMV 상세가 아예 조회되지 않음
    @Query("SELECT r FROM Report r JOIN FETCH r.study LEFT JOIN FETCH r.site JOIN FETCH r.cra LEFT JOIN FETCH r.coMonitor "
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
