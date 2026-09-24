package com.ctms.domain.dashboard.repository;

import com.ctms.domain.dashboard.dto.StatusCountDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DashboardMapper {

    /**
     * 리포트 상태별 건수
     */
    List<StatusCountDto> countReportsByStatus(@Param("studyIds") List<Long> studyIds,
                                              @Param("scopeCraId") Long scopeCraId,
                                              @Param("excludeDraft") boolean excludeDraft);

    /** 스터디에 배정됐지만 담당 CRA가 없는 사이트 — 이 상태면 리포트 생성 자체가 막힌다 */
    long countSitesWithoutCra();

    /** 활성 템플릿이 하나도 없는 활성 스터디 — 작성 화면이 빈 채로 뜬다 */
    long countStudiesWithoutActiveTemplate();

    /** CTMS role 미지정 사용자 — 로그인은 되지만 권한이 하나도 없다 */
    long countUsersWithoutRole();

    long countSitesByStage(@Param("stage") String stage);

    /** 이 CRA가 담당으로 배정된 사이트 수 */
    long countSitesAssignedToCra(@Param("craId") Long craId);
}
