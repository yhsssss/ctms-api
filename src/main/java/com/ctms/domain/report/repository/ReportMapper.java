package com.ctms.domain.report.repository;

import com.ctms.domain.report.dto.ReportSummaryDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ReportMapper {

    /**
     *
     * @param studyIds    소속 스터디 제한. null이면 제한 없음, 비어 있으면 결과 없음
     * @param scopeCraId  담당 CRA 제한 - 본인이 담당인 리포트만 확인 가능
     * @param excludeDraft PM - Draft 볼수 없음
     * @param ipmv        true 면 IPMV 만, false 면 IPMV 를 뺀 사이트 리포트만 — 둘은 화면도 권한도 따로
     */
    List<ReportSummaryDto> findReportsByCondition(
            @Param("studyId") Long studyId,
            @Param("siteId") Long siteId,
            @Param("reportType") String reportType,
            @Param("status") String status,
            @Param("craId") Long craId,
            @Param("studyIds") List<Long> studyIds,
            @Param("scopeCraId") Long scopeCraId,
            @Param("excludeDraft") boolean excludeDraft,
            @Param("ipmv") boolean ipmv
    );
}
