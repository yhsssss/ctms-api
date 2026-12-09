SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `user` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `name`             VARCHAR(100)    NOT NULL                      COMMENT '사용자명',
    `email`            VARCHAR(255)    NOT NULL                      COMMENT '이메일 (로그인 ID)',
    `password_hash`    VARCHAR(255)    NOT NULL                      COMMENT '비밀번호 해시',
    `role`             VARCHAR(10)     NULL                          COMMENT '실제 권한에 쓰는 CTMS 역할 ADMIN / PM / CRA / DM / VIEWER = role_override 가 있으면 그것, 없으면 auto_role',
    `auto_role`        VARCHAR(10)     NULL                          COMMENT 'portal 역할·직함으로 자동 계산한 역할 (로그인 때마다). 로컬 계정은 NULL',
    `role_override`    VARCHAR(10)     NULL                          COMMENT 'CTMS 관리자가 지정한 역할. 있으면 auto_role 보다 우선',
    `portal_user_id`   BIGINT          NULL                          COMMENT 'portal 사용자 ID (대조용)',
    `portal_role`      VARCHAR(50)     NULL                          COMMENT 'portal 역할 Administrator / System Administrator / User',
    `job_title`        VARCHAR(100)    NULL                          COMMENT '직함 (portal)',
    `sig_image_path`   VARCHAR(500)    NULL                          COMMENT 'PM 서명 이미지 경로',
    `is_active`        TINYINT(1)      NOT NULL DEFAULT 1            COMMENT '활성 여부',
    `token_version`    INT             NOT NULL DEFAULT 0            COMMENT '토큰 세대 — 로그아웃·비밀번호 변경·비활성화 때 올라가 이전 토큰을 무효로 함',
    `create_dttm`      DATETIME(6)     NOT NULL                      COMMENT '생성일시',
    `update_dttm`      DATETIME(6)     NULL                          COMMENT '수정일시',
    `create_user_id`   BIGINT          NULL                          COMMENT '생성자 ID',
    `update_user_id`   BIGINT          NULL                          COMMENT '수정자 ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_email` (`email`),
    UNIQUE KEY `uk_user_portal_id` (`portal_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='사용자';

CREATE TABLE `study` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `protocol_no`      VARCHAR(100)    NOT NULL                      COMMENT '프로토콜 번호',
    `title`            VARCHAR(500)    NOT NULL                      COMMENT '스터디명',
    `sponsor`          VARCHAR(200)    NOT NULL                      COMMENT '스폰서',
    `project_cd`       VARCHAR(100)    NULL                          COMMENT '내부 프로젝트 코드',
    `drug`             VARCHAR(200)    NULL                          COMMENT '약물명 또는 코드',
    `indication`       VARCHAR(300)    NULL                          COMMENT '적응증',
    `study_population` VARCHAR(50)     NULL                          COMMENT 'healthy / patient',
    `comments`         TEXT            NULL                          COMMENT '코멘트',
    `status`           VARCHAR(20)     NOT NULL DEFAULT 'active'     COMMENT 'active / closed',
    `ip_monitor_id`    BIGINT          NULL                          COMMENT 'IP Monitor(Unblinded) — IPMV 를 작성하는 사람. 역할과 무관(ADMIN 도 가능)',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_study_protocol_no` (`protocol_no`),
    UNIQUE KEY `uk_study_project_cd` (`project_cd`),
    CONSTRAINT `fk_study_ip_monitor` FOREIGN KEY (`ip_monitor_id`) REFERENCES `user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='스터디';

CREATE TABLE `study_member` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `study_id`         BIGINT          NOT NULL                      COMMENT '스터디 FK',
    `user_id`          BIGINT          NOT NULL                      COMMENT '멤버 FK',
    `role`             VARCHAR(20)     NOT NULL                      COMMENT 'PM / CRA',
    `is_pd`            TINYINT(1)      NOT NULL DEFAULT 0            COMMENT 'PD(Project Director) — 스터디당 1명, PM 멤버 중. PM/PA 리뷰 뒤 최종 리뷰·승인',
    `pd_study_key`     BIGINT GENERATED ALWAYS AS (CASE WHEN `is_pd` = 1 THEN `study_id` END) VIRTUAL
                                                                     COMMENT 'PD 1명 제약용 — PD 행만 study_id, 나머지 NULL',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `create_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_study_member` (`study_id`, `user_id`),
    UNIQUE KEY `uk_study_member_pd` (`pd_study_key`),
    CONSTRAINT `fk_sm_study` FOREIGN KEY (`study_id`) REFERENCES `study` (`id`),
    CONSTRAINT `fk_sm_user`  FOREIGN KEY (`user_id`)  REFERENCES `user`  (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='스터디 멤버 배정';

CREATE TABLE `study_site` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `study_id`         BIGINT          NOT NULL                      COMMENT '스터디 FK',
    `site_id`          BIGINT          NOT NULL                      COMMENT '사이트 FK',
    `site_no`          VARCHAR(20)     NULL                          COMMENT '스터디 안에서의 사이트 번호 (01, 02 ...). 비어 있을 수 있음(PSV 단계 등), 나중에 부여',
    `assigned_cra_id`  BIGINT          NULL                          COMMENT '담당 CRA FK (사이트당 1명, CRA는 여러 사이트 담당 가능)',
    `pi_name`          VARCHAR(100)    NULL                          COMMENT 'PI 이름 (스터디별로 다를 수 있음)',
    `crc_name`         VARCHAR(100)    NULL                          COMMENT 'CRC 이름',
    `crc_phone`        VARCHAR(50)     NULL                          COMMENT 'CRC 전화번호',
    `crc_email`        VARCHAR(200)    NULL                          COMMENT 'CRC 이메일',
    `pharmacy_id`      BIGINT          NULL                          COMMENT '이 사이트를 맡는 약국 FK (site.is_pharmacy = 1)',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_study_site` (`study_id`, `site_id`),
    UNIQUE KEY `uk_study_site_no` (`study_id`, `site_no`),
    KEY `idx_ss_assigned_cra` (`assigned_cra_id`),
    CONSTRAINT `fk_ss_study` FOREIGN KEY (`study_id`)        REFERENCES `study` (`id`),
    CONSTRAINT `fk_ss_site`  FOREIGN KEY (`site_id`)         REFERENCES `site`  (`id`),
    CONSTRAINT `fk_ss_cra`   FOREIGN KEY (`assigned_cra_id`) REFERENCES `user`  (`id`),
    CONSTRAINT `fk_ss_pharmacy` FOREIGN KEY (`pharmacy_id`) REFERENCES `site` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='스터디-사이트 배정';

CREATE TABLE `site` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `site_name`        VARCHAR(300)    NOT NULL                      COMMENT '기관명',
    `site_address`     VARCHAR(500)    NULL                          COMMENT '기관 주소',
    `pi_name`          VARCHAR(100)    NULL                          COMMENT '기본 PI 이름 — 스터디 배정 시 study_site 로 복사',
    `crc_name`         VARCHAR(100)    NULL                          COMMENT '기본 CRC 이름',
    `crc_phone`        VARCHAR(50)     NULL                          COMMENT '기본 CRC 전화번호',
    `crc_email`        VARCHAR(200)    NULL                          COMMENT '기본 CRC 이메일',
    `is_pharmacy`      TINYINT(1)      NOT NULL DEFAULT 0            COMMENT '약국 여부 — 스터디 사이트로 배정하지 않고 study_site.pharmacy_id 로 연결',
    `stage`          VARCHAR(20)     NOT NULL DEFAULT 'CANDIDATE'  COMMENT 'CANDIDATE / OFFICIAL',
    `status`           VARCHAR(20)     NOT NULL DEFAULT 'active'     COMMENT 'active / inactive',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='임상기관. 기관 번호는 스터디마다 다르므로 study_site.site_no 에 있음';

CREATE TABLE `report_template` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `study_id`         BIGINT          NOT NULL                      COMMENT '스터디 FK',
    `report_type`      VARCHAR(10)     NOT NULL                      COMMENT 'PSV / SIV / IMV / COV',
    `version_no`       INT             NOT NULL DEFAULT 1            COMMENT '버전 번호',
    `nickname`         VARCHAR(200)    NULL                          COMMENT '버전 닉네임',
    `is_active`        TINYINT(1)      NOT NULL DEFAULT 1            COMMENT '활성 버전 여부',
    `header_config`    TEXT            NULL                          COMMENT '보고서 헤더 필드 표시 여부 (JSON)',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_template_study_type_ver` (`study_id`, `report_type`, `version_no`),
    CONSTRAINT `fk_rt_study` FOREIGN KEY (`study_id`) REFERENCES `study` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 템플릿';

CREATE TABLE `template_section` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `template_id`      BIGINT          NOT NULL                      COMMENT '템플릿 FK',
    `section_title`    VARCHAR(300)    NOT NULL                      COMMENT '섹션 타이틀',
    `order_index`      INT             NOT NULL DEFAULT 0            COMMENT '섹션 순서',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    CONSTRAINT `fk_ts_template` FOREIGN KEY (`template_id`) REFERENCES `report_template` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='템플릿 섹션';

CREATE TABLE `template_question` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `template_id`      BIGINT          NOT NULL                      COMMENT '템플릿 FK',
    `section_id`       BIGINT          NULL                          COMMENT '섹션 FK (nullable)',
    `question_text`    TEXT            NOT NULL                      COMMENT '질문 내용',
    `note`             TEXT            NULL                          COMMENT '질문 아래 안내문 (범례 등). 작성 화면·PDF 에 표시',
    `order_index`      INT             NOT NULL DEFAULT 0            COMMENT '전체 순서',
    `is_deleted`       TINYINT(1)      NOT NULL DEFAULT 0            COMMENT 'soft delete',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    CONSTRAINT `fk_tq_template` FOREIGN KEY (`template_id`) REFERENCES `report_template`  (`id`),
    CONSTRAINT `fk_tq_section`  FOREIGN KEY (`section_id`)  REFERENCES `template_section` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='템플릿 질문';

CREATE TABLE `template_question_field` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `question_id`      BIGINT          NOT NULL                      COMMENT '질문 FK',
    `field_label`      VARCHAR(300)    NULL                          COMMENT '입력칸 라벨 (입력칸이 하나뿐이면 NULL)',
    `answer_type`      VARCHAR(20)     NOT NULL                      COMMENT 'TEXT / TEXTAREA / SINGLE_SELECT / MULTI_SELECT / DATE / NUMBER / TABLE',
    `response`         VARCHAR(500)    NULL                          COMMENT '선택지 목록 (e.g. Y,N,N/A) - SELECT 계열에서만 사용',
    `table_columns`    TEXT            NULL                          COMMENT 'TABLE 의 열 정의 JSON [{key,label,type,choices}] — 리포트에서 행을 추가하며 채움',
    `order_index`      INT             NOT NULL DEFAULT 0            COMMENT '질문 안에서의 입력칸 순서',
    `is_required`      TINYINT(1)      NOT NULL DEFAULT 0            COMMENT '필수 여부',
    `is_deleted`       TINYINT(1)      NOT NULL DEFAULT 0            COMMENT 'soft delete (report_answer 참조 보존)',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    KEY `ix_tqf_question` (`question_id`, `order_index`),
    CONSTRAINT `fk_tqf_question` FOREIGN KEY (`question_id`) REFERENCES `template_question` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='템플릿 질문 입력칸';

CREATE TABLE `report` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `study_id`         BIGINT          NOT NULL                      COMMENT '스터디 FK',
    `site_id`          BIGINT          NULL                          COMMENT '기관 FK. IPMV 는 사이트가 아니라 약국 방문이라 NULL — 장소는 visit_location 에 직접 입력',
    `cra_id`           BIGINT          NOT NULL                      COMMENT '작성자 FK — 담당 CRA, IPMV 는 스터디 IP Monitor',
    `co_monitor_id`    BIGINT          NULL                          COMMENT '공동 모니터 FK',
    `report_type`      VARCHAR(10)     NOT NULL                      COMMENT 'PSV / SIV / IMV / COV / IPMV(IP Monitoring Visit — 스터디 단위, 사이트 없음)',
    `template_id`      BIGINT          NOT NULL                      COMMENT '작성 시점에 고정된 템플릿 버전. approved 후에도 바뀌지 않음',
    `version_no`       INT             NOT NULL DEFAULT 1            COMMENT '버전 번호',
    `visit_type`       VARCHAR(20)     NOT NULL                      COMMENT 'on-site / remote',
    `status`           VARCHAR(30)     NOT NULL DEFAULT 'draft',
    `visit_date`       DATE            NULL                          COMMENT '방문일 (기간이면 시작일)',
    `visit_end_date`   DATE            NULL                          COMMENT '방문 종료일. NULL이면 단일 날짜',
    `visit_location`   VARCHAR(500)    NULL                          COMMENT '방문 장소',
    `additional_comments` TEXT          NULL                          COMMENT '추가 코멘트',
    `approved_by`      BIGINT          NULL                          COMMENT '승인자(스터디 PD) FK',
    `reviewer_id`      BIGINT          NULL                          COMMENT 'PM/PA 리뷰 담당 — Start review 를 누른 사람(Take over 로 바뀜). 재제출돼도 유지',
    `edit_version`     INT             NOT NULL DEFAULT 0            COMMENT '저장할 때마다 +1. 화면이 불러온 값과 다르면 저장 거부 (동시 수정 방지)',
    `submitted_at`     DATETIME(6)     NULL,
    `approved_at`      DATETIME(6)     NULL,
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    `update_user_id`   BIGINT          NULL,
    `single_visit_key`  VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN `report_type` IN ('PSV','SIV')
             THEN CONCAT(`study_id`, '-', `site_id`, '-', `report_type`)
             ELSE NULL END
    ) VIRTUAL                                                        COMMENT 'PSV/SIV 사이트당 1건 제한용 파생 키. 그 외 타입은 NULL이라 유니크 제약을 타지 않는다',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_report_version` (`site_id`, `study_id`, `report_type`, `version_no`),
    UNIQUE KEY `uk_report_single_visit` (`single_visit_key`),
    CONSTRAINT `fk_report_study`      FOREIGN KEY (`study_id`)      REFERENCES `study`           (`id`),
    CONSTRAINT `fk_report_template`   FOREIGN KEY (`template_id`)   REFERENCES `report_template` (`id`),
    CONSTRAINT `fk_report_site`       FOREIGN KEY (`site_id`)       REFERENCES `site`  (`id`),
    CONSTRAINT `fk_report_cra`        FOREIGN KEY (`cra_id`)        REFERENCES `user`  (`id`),
    CONSTRAINT `fk_report_co_monitor` FOREIGN KEY (`co_monitor_id`) REFERENCES `user`  (`id`),
    CONSTRAINT `fk_report_approved`   FOREIGN KEY (`approved_by`)   REFERENCES `user`  (`id`),
    CONSTRAINT `fk_report_reviewer`   FOREIGN KEY (`reviewer_id`)   REFERENCES `user`  (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트';

CREATE TABLE `site_action_item` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `study_id`            BIGINT       NOT NULL,
    `site_id`             BIGINT       NOT NULL,
    `identified_date`     DATE         NULL                          COMMENT '확인 일자',
    `description`         TEXT         NOT NULL                      COMMENT '조치 내용',
    `resolution`          TEXT         NULL                          COMMENT '중간/최종 경과',
    `assigned_to`         VARCHAR(200) NULL                          COMMENT '담당. Site / Sponsor 등 자유 입력',
    `status`              VARCHAR(20)  NOT NULL DEFAULT 'OPEN'       COMMENT 'OPEN / RESOLVED',
    `resolved_date`       DATE         NULL                          COMMENT '해결 일자',
    `create_dttm`         DATETIME(6)  NOT NULL,
    `update_dttm`         DATETIME(6)  NULL,
    `create_user_id`      BIGINT       NULL,
    `update_user_id`      BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `ix_sai_scope` (`study_id`, `site_id`, `status`),
    CONSTRAINT `fk_sai_study` FOREIGN KEY (`study_id`) REFERENCES `study` (`id`),
    CONSTRAINT `fk_sai_site`  FOREIGN KEY (`site_id`)  REFERENCES `site`  (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='사이트 조치 항목 (트래커)';

CREATE TABLE `report_action_item` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`           BIGINT       NOT NULL,
    `identified_date`     DATE         NULL                          COMMENT '확인 일자',
    `description`         TEXT         NULL                          COMMENT '조치 내용',
    `interim_description` TEXT         NULL                          COMMENT '중간/최종 경과',
    `assigned_to`         VARCHAR(200) NULL                          COMMENT '담당. Site / Sponsor 등 자유 입력',
    `status`              VARCHAR(20)  NOT NULL DEFAULT 'OPEN'       COMMENT 'OPEN / RESOLVED',
    `resolved_date`       DATE         NULL                          COMMENT '해결 일자',
    `source_item_id`      BIGINT       NULL                          COMMENT '가져온 site_action_item. 사본이므로 이후 내용은 서로 독립',
    `question_id`         BIGINT       NULL                          COMMENT '이 항목이 나온 질문 FK (질문의 Action item 체크). 직접 추가·트래커에서 가져온 항목은 NULL',
    `order_index`         INT          NOT NULL DEFAULT 0            COMMENT '표시 순서',
    `create_dttm`         DATETIME(6)  NOT NULL,
    `create_user_id`      BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `ix_rai_report` (`report_id`, `order_index`),
    CONSTRAINT `fk_rai_report` FOREIGN KEY (`report_id`) REFERENCES `report` (`id`),
    CONSTRAINT `fk_rai_source` FOREIGN KEY (`source_item_id`) REFERENCES `site_action_item` (`id`),
    CONSTRAINT `fk_rai_question` FOREIGN KEY (`question_id`) REFERENCES `template_question` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 조치 항목';

CREATE TABLE `report_answer` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`        BIGINT          NOT NULL,
    `field_id`         BIGINT          NOT NULL                      COMMENT '질문 입력칸 FK',
    `value`            TEXT            NULL                          COMMENT '입력값. MULTI_SELECT는 JSON 배열, TABLE은 행 목록 JSON',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `create_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_answer_report_field` (`report_id`, `field_id`),
    CONSTRAINT `fk_ra_report` FOREIGN KEY (`report_id`) REFERENCES `report`                  (`id`),
    CONSTRAINT `fk_ra_field`  FOREIGN KEY (`field_id`)  REFERENCES `template_question_field` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 답변';

CREATE TABLE `report_attachment` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`        BIGINT          NOT NULL,
    `file_name`        VARCHAR(500)    NOT NULL,
    `file_path`        VARCHAR(1000)   NOT NULL,
    `file_type`        VARCHAR(100)    NULL,
    `uploaded_by`      BIGINT          NOT NULL,
    `create_dttm`      DATETIME(6)     NOT NULL,
    `create_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    CONSTRAINT `fk_att_report`    FOREIGN KEY (`report_id`)   REFERENCES `report` (`id`),
    CONSTRAINT `fk_att_uploader`  FOREIGN KEY (`uploaded_by`) REFERENCES `user`   (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 첨부파일';

CREATE TABLE `report_snapshot` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`        BIGINT          NOT NULL,
    `seq`              INT             NOT NULL                      COMMENT '제출 회차 (1부터)',
    `payload`          TEXT            NOT NULL                      COMMENT '제출 시점의 헤더+답변+참석자 (JSON). 현재 상태와 비교해 변경 내역을 뽑는다',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `create_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_snapshot_report_seq` (`report_id`, `seq`),
    CONSTRAINT `fk_rs_report` FOREIGN KEY (`report_id`) REFERENCES `report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 제출 스냅샷';

CREATE TABLE `report_history` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`        BIGINT          NOT NULL,
    `actor_id`         BIGINT          NOT NULL                      COMMENT '행위자. CRA/PM 구분 없이 실제로 수행한 사용자',
    `action`           VARCHAR(30)     NOT NULL                      COMMENT 'CREATED / SUBMITTED / RESUBMITTED / COMMENTED / REVISION_REQUESTED / APPROVED',
    `from_status`      VARCHAR(30)     NULL                          COMMENT '전이 전 상태. 생성처럼 이전 상태가 없으면 NULL',
    `to_status`        VARCHAR(30)     NULL                          COMMENT '전이 후 상태',
    `comment_text`     TEXT            NULL,
    `create_dttm`      DATETIME(6)     NOT NULL,
    `create_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    KEY `ix_rh_report` (`report_id`, `create_dttm`),
    CONSTRAINT `fk_rh_report` FOREIGN KEY (`report_id`) REFERENCES `report` (`id`),
    CONSTRAINT `fk_rh_actor`  FOREIGN KEY (`actor_id`)  REFERENCES `user`   (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 변경 이력 (감사 추적)';

CREATE TABLE `report_comment` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`        BIGINT          NOT NULL,
    `author_id`        BIGINT          NOT NULL                      COMMENT '작성자',
    `content`          TEXT            NOT NULL,
    `is_deleted`       TINYINT(1)      NOT NULL DEFAULT 0            COMMENT '소프트 삭제. 하드 삭제하지 않는 이유는 CLAUDE.md 참고',
    `deleted_dttm`     DATETIME(6)     NULL,
    `deleted_user_id`  BIGINT          NULL,
    `create_dttm`      DATETIME(6)     NOT NULL,
    `create_user_id`   BIGINT          NOT NULL,
    `update_dttm`      DATETIME(6)     NULL,
    `update_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    KEY `ix_rc_report` (`report_id`, `create_dttm`),
    CONSTRAINT `fk_rc_report` FOREIGN KEY (`report_id`) REFERENCES `report` (`id`),
    CONSTRAINT `fk_rc_author` FOREIGN KEY (`author_id`) REFERENCES `user`   (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 코멘트 (감사 추적과 분리 - 삭제 가능)';

CREATE TABLE `report_attendee` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`        BIGINT          NOT NULL,
    `organization`     VARCHAR(300)    NULL,
    `name`             VARCHAR(100)    NOT NULL,
    `title`            VARCHAR(100)    NULL,
    `is_remote`        TINYINT(1)      NOT NULL DEFAULT 0            COMMENT '원격 참석 (On-site 방문에 Teams 등으로 들어온 사람)',
    `create_dttm`      DATETIME(6)     NOT NULL,
    `create_user_id`   BIGINT          NULL,
    PRIMARY KEY (`id`),
    CONSTRAINT `fk_attendee_report` FOREIGN KEY (`report_id`) REFERENCES `report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='리포트 참석자';

CREATE TABLE `question_bank` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_type`    VARCHAR(10)  NULL                          COMMENT 'PSV/SIV/IMV/COV/IPMV, NULL이면 공통',
    `section_hint`   VARCHAR(200) NULL                          COMMENT '섹션 이름 힌트',
    `label`          TEXT         NOT NULL                      COMMENT '질문 내용',
    `order_index`    INT          NOT NULL DEFAULT 0,
    `create_dttm`    DATETIME(6)  NOT NULL,
    `update_dttm`    DATETIME(6)  NULL,
    `create_user_id` BIGINT       NULL,
    `update_user_id` BIGINT       NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='질문 뱅크';

CREATE TABLE `question_bank_field` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `bank_id`        BIGINT       NOT NULL                      COMMENT '질문 뱅크 FK',
    `field_label`    VARCHAR(300) NULL                          COMMENT '입력칸 라벨 (입력칸이 하나뿐이면 NULL)',
    `answer_type`    VARCHAR(20)  NOT NULL                      COMMENT 'TEXT / TEXTAREA / SINGLE_SELECT / MULTI_SELECT / DATE / NUMBER',
    `response`       VARCHAR(500) NULL                          COMMENT '선택지 목록 - SELECT 계열에서만 사용',
    `order_index`    INT          NOT NULL DEFAULT 0            COMMENT '질문 안에서의 입력칸 순서',
    `is_required`    TINYINT(1)   NOT NULL DEFAULT 0            COMMENT '필수 여부',
    `create_dttm`    DATETIME(6)  NOT NULL,
    `create_user_id` BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `ix_qbf_bank` (`bank_id`, `order_index`),
    CONSTRAINT `fk_qbf_bank` FOREIGN KEY (`bank_id`) REFERENCES `question_bank` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='질문 뱅크 입력칸. 아무도 참조하지 않으므로 수정은 통째 교체 (소프트 삭제 없음)';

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

SET FOREIGN_KEY_CHECKS = 1;
