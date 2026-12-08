-- 약국(Pharmacy) — 사이트 등록 시 체크, 스터디 사이트마다 맡는 약국 지정 (2026-12-08)
SET NAMES utf8mb4;
ALTER TABLE `site`
    ADD COLUMN `is_pharmacy` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '약국 여부 — 약국은 스터디 사이트로 배정하지 않고 study_site.pharmacy_id 로 연결'
        AFTER `crc_email`;
ALTER TABLE `study_site`
    ADD COLUMN `pharmacy_id` BIGINT NULL COMMENT '이 사이트를 맡는 약국 FK (site.is_pharmacy = 1)' AFTER `crc_email`,
    ADD CONSTRAINT `fk_ss_pharmacy` FOREIGN KEY (`pharmacy_id`) REFERENCES `site` (`id`);

-- 스터디 Indication, 질문 아래 안내문(범례 등) (2026-12-08)
SET NAMES utf8mb4;
ALTER TABLE `study`
    ADD COLUMN `indication` VARCHAR(300) NULL COMMENT '적응증' AFTER `drug`;
ALTER TABLE `template_question`
    ADD COLUMN `note` TEXT NULL COMMENT '질문 아래 안내문 (범례 등). 작성 화면·PDF 에 표시' AFTER `question_text`;
