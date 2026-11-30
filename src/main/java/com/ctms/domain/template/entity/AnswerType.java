package com.ctms.domain.template.entity;

/**
 * 질문 입력칸 하나가 받는 값의 형태.
 * SELECT 계열만 {@link TemplateQuestionField#getResponse()}(콤마 구분 선택지 목록)을 사용함.
 */
public enum AnswerType {
    /** 한 줄 자유 텍스트 */
    TEXT,
    /** 여러 줄 자유 텍스트 */
    TEXTAREA,
    /** 선택지 중 하나 — 저장값은 선택지 문자열 그대로 */
    SINGLE_SELECT,
    /** 선택지 중 여러 개 — 저장값은 JSON 배열 문자열 (e.g. ["Y","N/A"]) */
    MULTI_SELECT,
    /** ISO 날짜 yyyy-MM-dd */
    DATE,
    /** 숫자 */
    NUMBER,
    /**
     * 표 — 열은 템플릿에서 정하고(table_columns), 리포트에서 행을 추가하며 채움.
     * 저장값은 행 목록 JSON (e.g. [{"c1":"01-002","c3":"X"}])
     */
    TABLE;

    public boolean isSelect() {
        return this == SINGLE_SELECT || this == MULTI_SELECT;
    }
}
