-- 리뷰 2단계: CRA → PM/PA(리뷰 담당 1명) → PD(스터디당 1명) → 승인 (2026-11-30)
-- 이 API 버전을 띄우기 전에 실행해야 한다 — ddl-auto: validate 라 컬럼이 없으면 API 가 뜨지 않음
--
-- 배포 뒤 할 일: 스터디마다 Team Members 에서 PD 를 지정해야 PM 이 "Send to PD" 를 할 수 있다.
-- 이미 승인된 리포트는 그대로 둔다 (승인자 = 당시 PM).
SET NAMES utf8mb4;

-- 스터디 PD — PM 멤버 중 1명. 1명 제약은 PD 행만 값을 갖는 생성 컬럼에 유니크 키로 건다
ALTER TABLE `study_member`
    ADD COLUMN `is_pd` TINYINT(1) NOT NULL DEFAULT 0
        COMMENT 'PD(Project Director) — 스터디당 1명, PM 멤버 중. PM/PA 리뷰 뒤 최종 리뷰·승인'
        AFTER `role`,
    ADD COLUMN `pd_study_key` BIGINT GENERATED ALWAYS AS (CASE WHEN `is_pd` = 1 THEN `study_id` END) VIRTUAL
        COMMENT 'PD 1명 제약용 — PD 행만 study_id, 나머지 NULL'
        AFTER `is_pd`,
    ADD UNIQUE KEY `uk_study_member_pd` (`pd_study_key`);

-- 리뷰 담당과 동시 수정 방지
ALTER TABLE `report`
    MODIFY COLUMN `approved_by` BIGINT NULL COMMENT '승인자(스터디 PD) FK',
    ADD COLUMN `reviewer_id` BIGINT NULL
        COMMENT 'PM/PA 리뷰 담당 — Start review 를 누른 사람(Take over 로 바뀜). 재제출돼도 유지'
        AFTER `approved_by`,
    ADD COLUMN `edit_version` INT NOT NULL DEFAULT 0
        COMMENT '저장할 때마다 +1. 화면이 불러온 값과 다르면 저장 거부 (동시 수정 방지)'
        AFTER `reviewer_id`,
    ADD CONSTRAINT `fk_report_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `user` (`id`);

-- 지금까지 리뷰를 시작한 PM 을 담당으로 — 리포트마다 마지막 REVIEW_STARTED 의 행위자
UPDATE `report` r
  JOIN (SELECT h.report_id, h.actor_id
          FROM `report_history` h
          JOIN (SELECT report_id, MAX(id) AS last_id
                  FROM `report_history`
                 WHERE `action` = 'REVIEW_STARTED'
                 GROUP BY report_id) last ON last.last_id = h.id) started ON started.report_id = r.id
   SET r.reviewer_id = started.actor_id;
