-- 로그아웃·토큰 무효화 (토큰 세대)
-- 이 API 버전을 띄우기 전에 실행해야 한다 — ddl-auto: validate 라 컬럼이 없으면 API 가 뜨지 않음
-- 기존 행은 0 으로 채워지고, 배포 전에 발급된 토큰(ver 없음 = 0)은 만료까지 그대로 쓰인다
SET NAMES utf8mb4;
ALTER TABLE `user`
    ADD COLUMN `token_version` INT NOT NULL DEFAULT 0
        COMMENT '토큰 세대 — 로그아웃·비밀번호 변경·비활성화 때 올라가 이전 토큰을 무효로 함'
        AFTER `is_active`;
