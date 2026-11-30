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
    // 이름은 중복될 수 있으므로 화면에서 복합키로 study id/site id 묶어서
    private Long studyId;
    private String studyName;
    private String protocolNo;
    private String projectCd;
    private Long siteId;
    private String siteName;
    private String siteNo;   // 스터디 안에서의 번호 (study_site). 배정 해제 시 null
    private String reportType;
    private Integer versionNo;
    private LocalDate visitDate;
    private LocalDate visitEndDate;
    private String visitType;
    private String status;
    private String craName;
    private LocalDateTime createDttm;
    private LocalDateTime updateDttm;
    private LocalDateTime approvedAt;
    /** PM/PA 리뷰 담당 — 대시보드에서 '내 차례'를 가리는 데 씀 */
    private Long reviewerId;
    private String reviewerName;
    /** 스터디 PD — PD 단계 리포트가 '내 차례'인지 */
    private Long pdId;
    /** IPMV 는 사이트가 없어 장소(약국)로 가리킴 */
    private String visitLocation;
}
