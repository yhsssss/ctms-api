package com.ctms.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    // Auth
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 토큰입니다"),

    // User
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다"),
    USER_INACTIVE(HttpStatus.FORBIDDEN, "비활성화된 계정입니다"),

    // Study
    STUDY_NOT_FOUND(HttpStatus.NOT_FOUND, "스터디를 찾을 수 없습니다"),
    STUDY_PROTOCOL_NO_DUPLICATE(HttpStatus.CONFLICT, "이미 사용 중인 Protocol No.입니다"),
    STUDY_PROJECT_CD_DUPLICATE(HttpStatus.CONFLICT, "이미 사용 중인 Project Code입니다"),
    MEMBER_ALREADY_ASSIGNED(HttpStatus.CONFLICT, "이미 배정된 멤버입니다"),
    SITE_NOT_ASSIGNED(HttpStatus.NOT_FOUND, "해당 스터디에 배정되지 않은 사이트입니다"),

    // Site
    SITE_NOT_FOUND(HttpStatus.NOT_FOUND, "사이트를 찾을 수 없습니다"),
    SITE_CD_DUPLICATE(HttpStatus.CONFLICT, "이미 사용 중인 Site Code입니다"),
    SITE_ALREADY_ASSIGNED(HttpStatus.CONFLICT, "이미 다른 스터디에 배정된 사이트입니다"),

    // Template
    TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "템플릿을 찾을 수 없습니다"),
    TEMPLATE_ALREADY_EXISTS(HttpStatus.CONFLICT, "해당 스터디와 리포트 유형의 템플릿이 이미 존재합니다"),
    SECTION_NOT_FOUND(HttpStatus.NOT_FOUND, "섹션을 찾을 수 없습니다"),
    QUESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "질문을 찾을 수 없습니다"),

    // Report
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "리포트를 찾을 수 없습니다"),
    REPORT_STATUS_INVALID(HttpStatus.BAD_REQUEST, "현재 상태에서 허용되지 않는 작업입니다"),
    REPORT_NOT_APPROVED(HttpStatus.BAD_REQUEST, "승인된 리포트만 PDF 다운로드가 가능합니다"),

    // File
    FILE_UPLOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "파일 업로드에 실패했습니다"),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "파일을 찾을 수 없습니다"),

    // Common
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "잘못된 입력값입니다");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }
}
