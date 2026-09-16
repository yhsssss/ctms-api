package com.ctms.domain.report.entity;

/**
 * 감사 추적에 남는 리포트 행위.
 * 값은 실제로 기록되는 것만 둠 — 쓰이지 않는 값을 미리 넣지 않음.
 */
public enum ReportAction {
    /** CRA 또는 PM이 초안을 만듦 */
    CREATED,
    /** DRAFT → SUBMITTED. 리뷰 요청 */
    SUBMITTED,
    /** REVISION_REQUESTED → SUBMITTED. 재수정 요청을 받은 뒤 다시 제출 */
    RESUBMITTED,
    /** PM이 코멘트를 남기며 리뷰 시작 (SUBMITTED → IN_REVIEW) */
    COMMENTED,
    /** PM이 재수정 요청 (IN_REVIEW → REVISION_REQUESTED) */
    REVISION_REQUESTED,
    /** PM이 승인 (IN_REVIEW → APPROVED) */
    APPROVED
}
