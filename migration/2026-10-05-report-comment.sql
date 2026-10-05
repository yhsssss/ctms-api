-- 코멘트를 report_comment로 분리

CREATE TABLE `report_comment` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT       COMMENT 'PK',
    `report_id`        BIGINT          NOT NULL,
    `author_id`        BIGINT          NOT NULL                      COMMENT '작성자',
    `content`          TEXT            NOT NULL,
    `is_deleted`       TINYINT(1)      NOT NULL DEFAULT 0            COMMENT '소프트 삭제',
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

-- 기존 COMMENTED 이력을 코멘트로 옮김
INSERT INTO `report_comment`
    (`report_id`, `author_id`, `content`, `create_dttm`, `create_user_id`)
SELECT `report_id`, `actor_id`, `comment_text`, `create_dttm`, `actor_id`
FROM `report_history`
WHERE `action` = 'COMMENTED' AND `comment_text` IS NOT NULL;

-- 옮긴 뒤 원본 제거. ReportAction 에서 COMMENTED 를 빼므로 남아 있으면 조회 시 깨짐
DELETE FROM `report_history` WHERE `action` = 'COMMENTED';
