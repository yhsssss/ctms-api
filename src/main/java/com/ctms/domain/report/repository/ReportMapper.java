package com.ctms.domain.report.repository;

import com.ctms.domain.report.dto.ReportSummaryDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ReportMapper {

    List<ReportSummaryDto> findReportsByCondition(
            @Param("studyId") Long studyId,
            @Param("siteId") Long siteId,
            @Param("reportType") String reportType,
            @Param("status") String status,
            @Param("craId") Long craId
    );
}
