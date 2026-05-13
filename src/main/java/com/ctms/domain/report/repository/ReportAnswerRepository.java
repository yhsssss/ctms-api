package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReportAnswerRepository extends JpaRepository<ReportAnswer, Long> {
    @Query("SELECT a FROM ReportAnswer a JOIN FETCH a.question WHERE a.report.id = :reportId")
    List<ReportAnswer> findByReportId(@Param("reportId") Long reportId);

    Optional<ReportAnswer> findByReportIdAndQuestionId(Long reportId, Long questionId);
    void deleteByReportId(Long reportId);

    @Query("SELECT COUNT(a) > 0 FROM ReportAnswer a WHERE a.question.template.id = :templateId")
    boolean existsByTemplateId(@Param("templateId") Long templateId);
}
