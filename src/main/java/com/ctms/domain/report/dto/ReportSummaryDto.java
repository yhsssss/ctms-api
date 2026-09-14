package com.ctms.domain.report.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
public class ReportSummaryDto {
    private Long id;
    private String studyName;
    private String siteName;
    private String reportType;
    private Integer versionNo;
    private LocalDate visitDate;
    private LocalDate visitEndDate;
    private String visitType;
    private String status;
    private String craName;
    private LocalDateTime createDttm;
    private LocalDateTime updateDttm;
}
