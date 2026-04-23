package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportReviewLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReportReviewLogRepository extends JpaRepository<ReportReviewLog, Long> {
    List<ReportReviewLog> findByReportIdOrderByCreateDttmAsc(Long reportId);
}
