package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReportAnswerRepository extends JpaRepository<ReportAnswer, Long> {

    /**
     * 응답 매핑이 트랜잭션 밖에서 field.question 까지 읽으므로 둘 다 fetch join 해야 함.
     */
    @Query("""
           SELECT a FROM ReportAnswer a
           JOIN FETCH a.field f
           JOIN FETCH f.question
           WHERE a.report.id = :reportId
           ORDER BY f.question.orderIndex, f.orderIndex
           """)
    List<ReportAnswer> findByReportId(@Param("reportId") Long reportId);

    /**
     * PDF 렌더링용 — 섹션 제목까지 필요해 한 단계 더 fetch 함.
     */
    @Query("""
           SELECT a FROM ReportAnswer a
           JOIN FETCH a.field f
           JOIN FETCH f.question q
           LEFT JOIN FETCH q.section s
           WHERE a.report.id = :reportId
           ORDER BY COALESCE(s.orderIndex, 9999), s.id, q.orderIndex, f.orderIndex
           """)
    List<ReportAnswer> findByReportIdWithSection(@Param("reportId") Long reportId);

    Optional<ReportAnswer> findByReportIdAndFieldId(Long reportId, Long fieldId);

    void deleteByReportId(Long reportId);

    @Query("SELECT COUNT(a) > 0 FROM ReportAnswer a WHERE a.field.question.template.id = :templateId")
    boolean existsByTemplateId(@Param("templateId") Long templateId);
}
