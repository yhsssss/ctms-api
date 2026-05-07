package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReportAttachmentRepository extends JpaRepository<ReportAttachment, Long> {
    List<ReportAttachment> findByReportId(Long reportId);
    void deleteByReportId(Long reportId);
}
