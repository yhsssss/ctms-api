-- portal 역할·직함으로 CTMS 역할 자동 부여 + 관리자 지정 역할 + 매핑표 role_mapping (2026-11-25)
-- 이 API 버전을 띄우기 전에 실행해야 한다 — ddl-auto: validate 라 컬럼이 없으면 API 가 뜨지 않음
-- 대상: 운영 CTMS DB, 개발 CTMS DB(kcrn-server ctms-db) 각각 한 번
--
-- 지금까지 관리자가 준 역할은 "관리자 지정"으로 옮겨 그대로 유지한다.
-- 역할이 비어 있던 portal 사용자는 다음 로그인 때 자동 역할(매핑)로 채워진다.
-- 로그인을 기다리지 않으려면 배포 뒤 ADMIN 으로 POST /api/admin/role-mapping/recalculate 를 한 번 부른다
-- (CTMS 에 저장된 portal 역할·직함으로 계산 — 한 번도 로그인하지 않은 사람은 CTMS 에 없어 해당 없음).
SET NAMES utf8mb4;

ALTER TABLE `user`
    MODIFY COLUMN `role` VARCHAR(10) NULL
        COMMENT '실제 권한에 쓰는 CTMS 역할 ADMIN / PM / CRA / DM / VIEWER = role_override 가 있으면 그것, 없으면 auto_role',
    ADD COLUMN `auto_role` VARCHAR(10) NULL
        COMMENT 'portal 역할·직함으로 자동 계산한 역할 (로그인 때마다). 로컬 계정은 NULL'
        AFTER `role`,
    ADD COLUMN `role_override` VARCHAR(10) NULL
        COMMENT 'CTMS 관리자가 지정한 역할. 있으면 auto_role 보다 우선'
        AFTER `auto_role`;

UPDATE `user` SET `role_override` = `role` WHERE `role` IS NOT NULL;

-- 매핑표 — 이후 수정은 이 표에 SQL 로 (재시작 불필요, README "Roles & Login")
CREATE TABLE `role_mapping` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT                  COMMENT 'PK',
    `match_field`  VARCHAR(20)  NOT NULL                                 COMMENT 'PORTAL_ROLE (portal user.role) / JOB_TITLE (portal user.job_title). PORTAL_ROLE 을 먼저 본다',
    `match_value`  VARCHAR(100) NOT NULL                                 COMMENT '비교할 값 — 앞뒤 공백·여러 칸 공백·대소문자 무시',
    `role`         VARCHAR(10)  NOT NULL                                 COMMENT '맞으면 줄 CTMS 역할 ADMIN / PM / CRA / DM / VIEWER. 어디에도 안 맞으면 VIEWER',
    `create_dttm`  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '생성일시',
    `update_dttm`  DATETIME(6)  NULL     ON UPDATE CURRENT_TIMESTAMP(6)  COMMENT '수정일시',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_mapping` (`match_field`, `match_value`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='portal 역할·직함 → CTMS 자동 역할. SQL 로 직접 고치고, 다음 로그인(또는 POST /api/admin/role-mapping/recalculate)부터 적용';

INSERT INTO `role_mapping` (`match_field`, `match_value`, `role`) VALUES
  ('PORTAL_ROLE', 'System Administrator',    'ADMIN'),
  ('PORTAL_ROLE', 'Administrator',           'ADMIN'),
  ('JOB_TITLE',   'Project Manager',         'PM'),
  ('JOB_TITLE',   'Project Associate',       'PM'),
  ('JOB_TITLE',   'Project Assistant',       'PM'),
  ('JOB_TITLE',   'CRA',                     'CRA'),
  ('JOB_TITLE',   'CRA I',                   'CRA'),
  ('JOB_TITLE',   'CRA II',                  'CRA'),
  ('JOB_TITLE',   'CRA III',                 'CRA'),
  ('JOB_TITLE',   'Data Manager',            'DM'),
  ('JOB_TITLE',   'Data Associate',          'DM'),
  ('JOB_TITLE',   'Data Assistant',          'DM'),
  ('JOB_TITLE',   'Data and STAT Manager',   'DM'),
  ('JOB_TITLE',   'Data and STAT Associate', 'DM');

-- (선택) 지금 portal 사용자 모두를 매핑으로 다시 맞추려면 — 관리자가 줬던 역할이 사라진다:
-- UPDATE `user` SET `role_override` = NULL WHERE `portal_user_id` IS NOT NULL;
