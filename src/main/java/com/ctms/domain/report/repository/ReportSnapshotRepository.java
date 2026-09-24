package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ReportSnapshotRepository extends JpaRepository<ReportSnapshot, Long> {

    @Query("SELECT MAX(s.seq) FROM ReportSnapshot s WHERE s.report.id = :reportId")
    Optional<Integer> findMaxSeq(@Param("reportId") Long reportId);

    /** 가장 최근 제출본 — 현재 상태와 비교할 기준 */
    Optional<ReportSnapshot> findFirstByReportIdOrderBySeqDesc(Long reportId);

    void deleteByReportId(Long reportId);
}
