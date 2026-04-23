package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportAnswerRepository extends JpaRepository<ReportAnswer, Long> {
    List<ReportAnswer> findByReportId(Long reportId);
    Optional<ReportAnswer> findByReportIdAndQuestionId(Long reportId, Long questionId);
    void deleteByReportId(Long reportId);
}
