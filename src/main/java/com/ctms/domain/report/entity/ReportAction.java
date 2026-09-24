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
    /** SUBMITTED → DRAFT. 작성자가 제출을 취소해 다시 편집 가능한 상태로 되돌림 */
    WITHDRAWN,
    /** 제출된 리포트를 PM/ADMIN 이 직접 수정. 변경 내용은 제출 스냅샷과 비교해서 본다 */
    EDITED,
    /** REVISION_REQUESTED → SUBMITTED. 재수정 요청을 받은 뒤 다시 제출 */
    RESUBMITTED,
    /** PM이 리뷰 착수 (SUBMITTED → IN_REVIEW) */
    REVIEW_STARTED,
    /** 코멘트. 상태를 바꾸지 않으므로 몇 번이든 남길 수 있다 */
    COMMENTED,
    /** PM이 재수정 요청 (IN_REVIEW → REVISION_REQUESTED) */
    REVISION_REQUESTED,
    /** PM이 승인 (IN_REVIEW → APPROVED) */
    APPROVED
}
