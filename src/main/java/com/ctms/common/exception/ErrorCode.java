package com.ctms.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    // Auth
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication required"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Access denied"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "Invalid token"),

    // User
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User not found"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email is already in use"),
    USER_INACTIVE(HttpStatus.FORBIDDEN, "Account is inactive"),
    PORTAL_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Login is temporarily unavailable. Please try again later."),
    // 로그인 실패 제한 — 문구는 portal 로그인 화면(loginProcess.php)과 같게
    BAD_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password."),
    ACCOUNT_LOCKED(HttpStatus.LOCKED, "Your account has been locked. Please contact your administrator."),
    LOGIN_IP_BLOCKED(HttpStatus.TOO_MANY_REQUESTS, "Too many failed login attempts from your network. Please try again later."),
    // 비밀번호 변경 — 401 이면 프론트가 로그아웃시키므로 400
    CURRENT_PASSWORD_INCORRECT(HttpStatus.BAD_REQUEST, "Current password is incorrect."),
    NEW_PASSWORD_INVALID(HttpStatus.BAD_REQUEST, "The new password cannot start or end with a space or contain a backslash (\\)."),
    NEW_PASSWORD_SAME(HttpStatus.BAD_REQUEST, "The new password must be different from the current password."),
    // portal 쓰기 보류 중 (2026-11-24) — portal 계정은 portal 에서 비밀번호를 바꾼다
    PORTAL_PASSWORD_CHANGE_DISABLED(HttpStatus.BAD_REQUEST, "Portal accounts must change their password in the portal."),
    ASSIGNEE_INACTIVE(HttpStatus.BAD_REQUEST, "Cannot assign: this user is inactive"),

    // Study
    STUDY_NOT_FOUND(HttpStatus.NOT_FOUND, "Study not found"),
    STUDY_PROTOCOL_NO_DUPLICATE(HttpStatus.CONFLICT, "Protocol number is already in use"),
    STUDY_PROJECT_CD_DUPLICATE(HttpStatus.CONFLICT, "Project code is already in use"),
    MEMBER_ALREADY_ASSIGNED(HttpStatus.CONFLICT, "Member is already assigned"),
    SITE_NOT_ASSIGNED(HttpStatus.CONFLICT, "This site is not assigned to the selected study"),
    CRA_NOT_STUDY_MEMBER(HttpStatus.BAD_REQUEST, "Cannot assign: this CRA is not a member of the study"),
    CRA_HAS_ASSIGNED_SITES(HttpStatus.CONFLICT, "Cannot remove: this CRA is assigned to sites in this study. Reassign those sites first."),

    // Site
    SITE_NOT_FOUND(HttpStatus.NOT_FOUND, "Site not found"),
    SITE_NO_DUPLICATE(HttpStatus.CONFLICT, "This site number is already used in the study"),
    SITE_ALREADY_ASSIGNED(HttpStatus.CONFLICT, "Site is already assigned to another study"),
    SITE_HAS_REPORTS(HttpStatus.CONFLICT, "Cannot delete: this site has reports. Delete all reports first."),
    SITE_ASSIGNED_TO_STUDY(HttpStatus.CONFLICT, "Cannot delete: this site is assigned to a study. Unassign it first."),
    SITE_HAS_ASSIGNED_STUDIES(HttpStatus.CONFLICT, "Cannot deactivate: this site is assigned to a study. Unassign it first."),
    SITE_IS_INACTIVE(HttpStatus.CONFLICT, "Cannot assign: this site is inactive. Activate it first."),
    SITE_STATUS_INVALID(HttpStatus.BAD_REQUEST, "Status must be either 'active' or 'inactive'"),
    SITE_IS_PHARMACY(HttpStatus.CONFLICT, "A pharmacy cannot be assigned as a study site. Select it as the site's pharmacy instead."),
    SITE_NOT_PHARMACY(HttpStatus.BAD_REQUEST, "The selected site is not a pharmacy"),
    PHARMACY_IN_USE(HttpStatus.CONFLICT, "This pharmacy is linked to study sites. Remove it from those sites first."),
    SITE_PHARMACY_TYPE_LOCKED(HttpStatus.CONFLICT, "Cannot mark as pharmacy: this site is assigned to a study."),
    SITE_ALREADY_OFFICIAL(HttpStatus.CONFLICT, "This site is already an official site"),
    SITE_NO_REQUIRED(HttpStatus.CONFLICT, "Assign a site number (site selection) before creating SIV, IMV or COV reports"),
    SITE_NO_INVALID(HttpStatus.BAD_REQUEST, "Site number may contain only letters, digits and '-' (max 20)"),
    SITE_NO_LOCKED(HttpStatus.CONFLICT, "Cannot change the site number: this site already has SIV/IMV/COV reports in the study"),

    // Study (delete)
    STUDY_HAS_SITES(HttpStatus.CONFLICT, "Cannot delete: this study has assigned sites. Remove all sites first."),
    STUDY_HAS_REPORTS(HttpStatus.CONFLICT, "Cannot delete: this study has reports. Delete all reports first."),

    // Template
    TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "Template not found"),
    TEMPLATE_ALREADY_EXISTS(HttpStatus.CONFLICT, "A template for this study and report type already exists"),
    TEMPLATE_IN_USE(HttpStatus.CONFLICT, "Cannot delete: reports have been submitted using this template version"),
    TEMPLATE_LOCKED(HttpStatus.CONFLICT, "This version is already used by reports and can no longer be edited. Create a new version to make changes."),
    TEMPLATE_NOT_STUDY_MEMBER(HttpStatus.FORBIDDEN, "Only members of this study can edit its templates"),
    SECTION_NOT_FOUND(HttpStatus.NOT_FOUND, "Section not found"),
    SECTION_NOT_EMPTY(HttpStatus.CONFLICT, "This section still has questions. Delete or move them first."),
    QUESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "Question not found"),
    QUESTION_FIELD_NOT_FOUND(HttpStatus.NOT_FOUND, "Question input field not found"),
    ANSWER_TYPE_INVALID(HttpStatus.BAD_REQUEST, "Answer type must be one of TEXT, TEXTAREA, SINGLE_SELECT, MULTI_SELECT, DATE, NUMBER"),
    SELECT_CHOICES_REQUIRED(HttpStatus.BAD_REQUEST, "A select field must define its choices"),

    // Question Bank
    QUESTION_BANK_NOT_FOUND(HttpStatus.NOT_FOUND, "Question bank item not found"),

    // Report
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "Report not found"),
    REPORT_ALREADY_EXISTS(HttpStatus.CONFLICT, "A report of this type already exists for this site. PSV, SIV and COV are limited to one per site in a study."),
    REPORT_SITE_CLOSED_OUT(HttpStatus.CONFLICT, "This site already has a COV report, so no further IMV reports can be created."),
    REPORT_STATUS_INVALID(HttpStatus.BAD_REQUEST, "This action is not allowed in the current report status"),
    REPORT_NOT_APPROVED(HttpStatus.BAD_REQUEST, "Only approved reports can be downloaded as PDF"),
    VISIT_DATE_RANGE_INVALID(HttpStatus.BAD_REQUEST, "Visit end date cannot be earlier than the start date"),
    SITE_CRA_NOT_ASSIGNED(HttpStatus.CONFLICT, "No CRA is assigned to this site in the study. Assign one first."),
    REPORT_TEMPLATE_REQUIRED(HttpStatus.CONFLICT, "This study has no active template for this report type. Create one first."),
    NOT_ASSIGNED_CRA(HttpStatus.FORBIDDEN, "Only the CRA assigned to this site can write this report"),
    REPORT_CREATE_CRA_ONLY(HttpStatus.FORBIDDEN, "Reports are written by the assigned CRA. A PM reviews them once submitted."),
    REPORT_AUTHOR_ONLY(HttpStatus.FORBIDDEN, "Only the assigned CRA can edit, submit, withdraw or delete this report. A PM can edit it once the review has started."),
    ANSWER_VALUE_INVALID(HttpStatus.BAD_REQUEST, "Answer value does not match the field's answer type"),
    REQUIRED_ANSWER_MISSING(HttpStatus.BAD_REQUEST, "Cannot submit: some required questions are unanswered"),
    REPORT_LOCKED_FOR_REVIEW(HttpStatus.CONFLICT, "This report is under review. Withdraw the submission to edit it."),
    CHANGE_REASON_REQUIRED(HttpStatus.BAD_REQUEST, "A reason is required when editing a report that is under review"),
    REVISION_COMMENT_REQUIRED(HttpStatus.BAD_REQUEST, "Explain what needs to be revised before sending the report back"),
    TABLE_COLUMNS_INVALID(HttpStatus.BAD_REQUEST, "A table needs at least one column, and every column needs a name and a valid type"),
    REPORT_EDIT_CONFLICT(HttpStatus.CONFLICT, "Someone else saved this report while you were editing. Reload it and apply your changes again."),

    // Review workflow — CRA → PM/PA → PD
    REVIEW_NOT_STUDY_PM(HttpStatus.FORBIDDEN, "Only PMs who are members of this study can review its reports"),
    REVIEW_PD_NOT_FIRST_REVIEWER(HttpStatus.FORBIDDEN, "The study PD reviews reports after a PM, so the PD cannot start the first review"),
    REVIEW_ASSIGNED_TO_OTHER(HttpStatus.CONFLICT, "Another PM is assigned to this review. Use Take over if you need to review it instead."),
    REVIEW_NOT_ASSIGNED_TO_YOU(HttpStatus.FORBIDDEN, "Only the PM assigned to this review can do this"),
    REVIEW_ALREADY_YOURS(HttpStatus.CONFLICT, "You are already assigned to this review"),
    REVIEW_PD_ONLY(HttpStatus.FORBIDDEN, "Only the PD of this study can do this at the PD review stage"),
    IPMV_MONITOR_ONLY(HttpStatus.FORBIDDEN, "Only the IP Monitor assigned to this study can write its IP Monitoring Visit reports"),
    STUDY_PD_NOT_ASSIGNED(HttpStatus.CONFLICT, "This study has no PD yet. Assign one in Team Members before sending reports to the PD."),
    PD_MUST_BE_PM_MEMBER(HttpStatus.BAD_REQUEST, "The PD must be a PM member of this study"),

    // Action item
    ACTION_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "Action item not found"),

    // File
    FILE_UPLOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "File upload failed"),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "File not found"),

    // Common
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "Comment not found"),
    COMMENT_NOT_AUTHOR(HttpStatus.FORBIDDEN, "Only the author can delete this comment"),
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "Invalid input");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }
}
