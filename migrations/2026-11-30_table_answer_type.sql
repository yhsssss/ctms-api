-- 표(TABLE) 답변 타입 (2026-11-30)
-- 열은 템플릿에서 정하고(table_columns), 리포트에서 행을 추가하며 채운다. 답변은 기존 report_answer.value 에 행 목록 JSON
-- 이 API 버전을 띄우기 전에 실행해야 한다 — ddl-auto: validate 라 컬럼이 없으면 API 가 뜨지 않음
SET NAMES utf8mb4;
ALTER TABLE `template_question_field`
    MODIFY COLUMN `answer_type` VARCHAR(20) NOT NULL
        COMMENT 'TEXT / TEXTAREA / SINGLE_SELECT / MULTI_SELECT / DATE / NUMBER / TABLE',
    ADD COLUMN `table_columns` TEXT NULL
        COMMENT 'TABLE 의 열 정의 JSON [{key,label,type,choices}] — 리포트에서 행을 추가하며 채움'
        AFTER `response`;
