-- 섹션 없는 질문 → 제목 없는 섹션 (2026-12-09)
-- 에디터에서 "섹션 밖 질문" 묶음도 섹션처럼 끌어 옮길 수 있도록, section_id 가 NULL 인 질문을
-- 템플릿마다 맨 앞의 제목 없는 섹션('') 하나로 옮긴다. 화면·PDF 에서 보이는 위치와 번호는 그대로 (맨 앞, 1, 2 …)
-- API 는 NULL 도 계속 읽을 수 있어 순서와 상관없이 실행해도 된다. 두 번 실행해도 옮길 질문이 없으면 아무 일 없음
SET NAMES utf8mb4;

CREATE TEMPORARY TABLE tmp_unsectioned AS
    SELECT DISTINCT template_id FROM template_question WHERE section_id IS NULL;

-- 기존 섹션을 한 칸씩 뒤로
UPDATE template_section
   SET order_index = order_index + 1
 WHERE template_id IN (SELECT template_id FROM tmp_unsectioned);

INSERT INTO template_section (template_id, section_title, order_index, create_dttm)
SELECT template_id, '', 0, NOW(6) FROM tmp_unsectioned;

UPDATE template_question q
  JOIN template_section s
    ON s.template_id = q.template_id AND s.section_title = '' AND s.order_index = 0
   SET q.section_id = s.id
 WHERE q.section_id IS NULL;

DROP TEMPORARY TABLE tmp_unsectioned;

-- 질문에서 체크한 Action Item — 어느 질문에서 나온 항목인지 (2026-12-09)
ALTER TABLE `report_action_item`
    ADD COLUMN `question_id` BIGINT NULL COMMENT '이 항목이 나온 질문 FK (질문의 Action item 체크). 직접 추가·트래커에서 가져온 항목은 NULL' AFTER `source_item_id`,
    ADD CONSTRAINT `fk_rai_question` FOREIGN KEY (`question_id`) REFERENCES `template_question` (`id`);

-- IPMV 체크리스트의 'Action Item Identified' 선택지는 위 기능으로 대체 — 선택지는 Comments 만 남김
UPDATE `template_question_field` f
  JOIN `template_question` q ON q.id = f.question_id
  JOIN `report_template` t ON t.id = q.template_id
   SET f.response = 'Comments', f.field_label = 'Comments'
 WHERE t.report_type = 'IPMV' AND f.answer_type = 'MULTI_SELECT'
   AND f.response = 'Comments,Action Item Identified';

UPDATE `report_answer` a
  JOIN `template_question_field` f ON f.id = a.field_id
  JOIN `template_question` q ON q.id = f.question_id
  JOIN `report_template` t ON t.id = q.template_id
   SET a.value = CASE WHEN a.value LIKE '%"Comments"%' THEN '["Comments"]' ELSE NULL END
 WHERE t.report_type = 'IPMV' AND f.answer_type = 'MULTI_SELECT' AND f.response = 'Comments'
   AND a.value LIKE '%Action Item Identified%';
