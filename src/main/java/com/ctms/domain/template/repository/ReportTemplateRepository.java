package com.ctms.domain.template.repository;

import com.ctms.domain.template.entity.ReportTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, Long> {
    Optional<ReportTemplate> findByStudyIdAndReportType(Long studyId, String reportType);
    boolean existsByStudyIdAndReportType(Long studyId, String reportType);
    List<ReportTemplate> findByStudyId(Long studyId);
}
