-- IP Monitoring Visit Report (IPMV) (2026-11-30)
-- 스터디 단위 리포트 — 사이트가 아니라 약국 방문이라 report.site_id 가 비고, 장소는 visit_location 에 직접 입력.
-- 작성자는 스터디마다 지정한 IP Monitor(Unblinded) 1명. 리뷰는 PM/PA → PD
-- 이 API 버전을 띄우기 전에 실행해야 한다 — ddl-auto: validate 라 컬럼이 없으면 API 가 뜨지 않음
--
-- 배포 뒤 할 일: IPMV 를 쓰는 스터디에서 Study Setup 의 IP Monitor 를 지정하고, Report Templates 에서 IPMV 템플릿을 만든다.
SET NAMES utf8mb4;

ALTER TABLE `study`
    ADD COLUMN `ip_monitor_id` BIGINT NULL
        COMMENT 'IP Monitor(Unblinded) — IPMV 를 작성하는 사람. 역할과 무관(ADMIN 도 가능)'
        AFTER `status`,
    ADD CONSTRAINT `fk_study_ip_monitor` FOREIGN KEY (`ip_monitor_id`) REFERENCES `user` (`id`);

ALTER TABLE `report`
    MODIFY COLUMN `site_id` BIGINT NULL
        COMMENT '기관 FK. IPMV 는 사이트가 아니라 약국 방문이라 NULL — 장소는 visit_location 에 직접 입력',
    MODIFY COLUMN `cra_id` BIGINT NOT NULL
        COMMENT '작성자 FK — 담당 CRA, IPMV 는 스터디 IP Monitor',
    MODIFY COLUMN `report_type` VARCHAR(10) NOT NULL
        COMMENT 'PSV / SIV / IMV / COV / IPMV(IP Monitoring Visit — 스터디 단위, 사이트 없음)';
