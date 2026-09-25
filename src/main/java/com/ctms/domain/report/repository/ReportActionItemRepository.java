package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportActionItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReportActionItemRepository extends JpaRepository<ReportActionItem, Long> {
    List<ReportActionItem> findByReportIdOrderByOrderIndex(Long reportId);
    void deleteByReportId(Long reportId);
}
