package com.ctms.domain.template.repository;

import com.ctms.domain.template.entity.ReportTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, Long> {

    // 스터디의 모든 템플릿 (버전 포함)
    List<ReportTemplate> findByStudyId(Long studyId);

    // 특정 study+reportType의 모든 버전, 버전 내림차순
    List<ReportTemplate> findByStudyIdAndReportTypeOrderByVersionNoDesc(Long studyId, String reportType);

    // 활성 버전 조회
    Optional<ReportTemplate> findByStudyIdAndReportTypeAndIsActiveTrue(Long studyId, String reportType);

    // 다음 버전 번호 계산
    @Query("SELECT COALESCE(MAX(t.versionNo), 0) FROM ReportTemplate t WHERE t.study.id = :studyId AND t.reportType = :reportType")
    int findMaxVersionNo(@Param("studyId") Long studyId, @Param("reportType") String reportType);

    // 해당 study+reportType 존재 여부
    boolean existsByStudyIdAndReportType(Long studyId, String reportType);

    // 특정 reportType의 모든 스터디 active 버전 (cross-study 복사용), 특정 studyId 제외
    @Query("SELECT t FROM ReportTemplate t JOIN FETCH t.study WHERE t.reportType = :reportType AND t.isActive = true AND t.study.id <> :excludeStudyId")
    List<ReportTemplate> findActiveByReportTypeExcludingStudy(@Param("reportType") String reportType, @Param("excludeStudyId") Long excludeStudyId);
}
