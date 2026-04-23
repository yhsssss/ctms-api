package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportAttendee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReportAttendeeRepository extends JpaRepository<ReportAttendee, Long> {
    List<ReportAttendee> findByReportId(Long reportId);
    void deleteByReportId(Long reportId);
}
