package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportAction;
import com.ctms.domain.report.entity.ReportHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReportHistoryRepository extends JpaRepository<ReportHistory, Long> {

    /** 응답 매핑이 트랜잭션 밖에서 actor.name을 읽으므로 fetch join 이 필요함 */
    @Query("""
           SELECT h FROM ReportHistory h
           JOIN FETCH h.actor
           WHERE h.report.id = :reportId
           ORDER BY h.createDttm ASC, h.id ASC
           """)
    List<ReportHistory> findByReportId(@Param("reportId") Long reportId);

    /** Study Workspace — 리포트별 반려 횟수. [reportId, count] */
    @Query("SELECT h.report.id, COUNT(h) FROM ReportHistory h "
         + "WHERE h.report.study.id = :studyId AND h.action = :action "
         + "GROUP BY h.report.id")
    List<Object[]> countByStudyAndAction(@Param("studyId") Long studyId,
                                         @Param("action") ReportAction action);

    void deleteByReportId(Long reportId);
}
