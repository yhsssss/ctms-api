package com.ctms.domain.report.entity;

/**
 * CRA 작성 → PM/PA 리뷰(IN_REVIEW) → PD 최종 리뷰(PD_REVIEW) → 승인.
 * 두 리뷰 단계 어디서든 Send back 하면 REVISION_REQUESTED 로 CRA 에게 돌아감
 */
public enum ReportStatus {
    DRAFT,
    SUBMITTED,
    IN_REVIEW,
    PD_REVIEW,
    REVISION_REQUESTED,
    APPROVED
}
