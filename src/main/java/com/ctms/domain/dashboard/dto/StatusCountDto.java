package com.ctms.domain.dashboard.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 리포트 상태별 건수 한 행 */
@Getter
@Setter
@NoArgsConstructor
public class StatusCountDto {
    private String status;
    private long cnt;
}
