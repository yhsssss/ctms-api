package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.Report;
import com.ctms.domain.report.entity.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Long> {

    List<Report> findByCraIdOrderByCreateDttmDesc(Long craId);

    List<Report> findByStatusOrderByCreateDttmDesc(ReportStatus status);

    @Query("SELECT MAX(r.versionNo) FROM Report r WHERE r.site.id = :siteId AND r.reportType = :reportType")
    Optional<Integer> findMaxVersionNo(@Param("siteId") Long siteId, @Param("reportType") String reportType);

    List<Report> findByStudyIdAndStatus(Long studyId, ReportStatus status);
}
