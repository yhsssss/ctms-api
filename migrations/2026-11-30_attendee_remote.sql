-- 참석자 원격 참석 표시 (2026-11-30)
-- On-site 방문(IMV·SIV·COV 등)에 Teams 등으로 들어온 참석자를 따로 표시한다. 방문 전체의 On-site/Remote 와는 별개
-- 이 API 버전을 띄우기 전에 실행해야 한다 — ddl-auto: validate 라 컬럼이 없으면 API 가 뜨지 않음
--
-- 지금까지는 직함 뒤에 "(Remote)" 를 직접 적어 표시했으므로, 그런 행은 체크로 옮기고 직함에서 글자를 뗀다.
-- 이미 제출된 리포트의 제출본(report_snapshot)은 그대로 둔다 — 제출 당시 모습이라 고치지 않음
SET NAMES utf8mb4;
ALTER TABLE `report_attendee`
    ADD COLUMN `is_remote` TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '원격 참석 (On-site 방문에 Teams 등으로 들어온 사람)'
        AFTER `title`;

UPDATE `report_attendee`
   SET `is_remote` = 1,
       `title` = NULLIF(TRIM(SUBSTRING(`title`, 1, CHAR_LENGTH(`title`) - CHAR_LENGTH('(Remote)'))), '')
 WHERE `title` LIKE '%(Remote)';
