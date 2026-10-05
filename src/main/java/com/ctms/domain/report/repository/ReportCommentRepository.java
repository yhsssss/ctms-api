package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReportCommentRepository extends JpaRepository<ReportComment, Long> {

    @Query("""
           SELECT c FROM ReportComment c
           JOIN FETCH c.author
           WHERE c.report.id = :reportId AND c.deleted = false
           ORDER BY c.createDttm ASC, c.id ASC
           """)
    List<ReportComment> findByReportId(@Param("reportId") Long reportId);

    void deleteByReportId(Long reportId);
}
