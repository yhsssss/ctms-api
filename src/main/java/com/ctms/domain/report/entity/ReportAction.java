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
    /** PM이 리뷰 착수 (SUBMITTED → IN_REVIEW). 누른 사람이 리뷰 담당 */
    REVIEW_STARTED,
    /** 같은 스터디의 다른 PM/PA 가 리뷰 담당을 가져감. 상태는 그대로 */
    REVIEW_TAKEN_OVER,
    /** 담당 PM 이 PD 에게 넘김 (IN_REVIEW → PD_REVIEW) */
    SENT_TO_PD,
    /** 담당 PM 또는 PD 가 재수정 요청 (IN_REVIEW / PD_REVIEW → REVISION_REQUESTED) */
    REVISION_REQUESTED,
    /** PD 가 승인 (PD_REVIEW → APPROVED) */
    APPROVED
}
