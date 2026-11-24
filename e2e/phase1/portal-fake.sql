-- 가짜 portal DB (연동 1단계 시험용). 운영 portal 의 user / user_login_fail 중 CTMS 가 읽는 열만.
-- CTMS 는 운영처럼 SELECT 만 있는 계정(ctms_ro)으로 붙는다 — 쓰기를 시도하면 DB 가 거부한다.
CREATE DATABASE IF NOT EXISTS epassc5_kcrn_portal DEFAULT CHARACTER SET utf8mb4;
USE epassc5_kcrn_portal;

CREATE TABLE user (
  idx        INT AUTO_INCREMENT PRIMARY KEY,
  id         VARCHAR(100) NOT NULL,
  password   VARCHAR(64)  NOT NULL,
  first_name VARCHAR(50),
  last_name  VARCHAR(50),
  email      VARCHAR(100),
  role       VARCHAR(50),
  job_title  VARCHAR(100),
  locked     CHAR(1) DEFAULT 'N',
  locked_dt  VARCHAR(20),
  revoked    CHAR(1) DEFAULT 'N',
  fail_count INT DEFAULT 0
);

-- portal 은 날짜를 문자열로 남긴다
CREATE TABLE user_login_fail (
  idx           INT AUTO_INCREMENT PRIMARY KEY,
  id            VARCHAR(100),
  ip            VARCHAR(45),
  fail_datetime VARCHAR(20)
);

INSERT INTO user (idx, id, password, first_name, last_name, email, role, job_title, locked, revoked, fail_count) VALUES
 (101, 'puser@test.com',    MD5('Portal#123'), 'Pat',  'User',    'puser@test.com',    'Staff',         'CRA', 'N', 'N', 0),
 (102, 'plock@test.com',    MD5('Portal#123'), 'Lou',  'Locked',  'plock@test.com',    'Staff',         'CRA', 'Y', 'N', 5),
 (103, 'prevoked@test.com', MD5('Portal#123'), 'Rae',  'Revoked', 'prevoked@test.com', 'Staff',         'CRA', 'N', 'Y', 0),
 (104, 'pslash@test.com',   MD5('abcd'),       'Sam',  'Slash',   'pslash@test.com',   'Staff',         'CRA', 'N', 'N', 0),
 (105, 'pfail@test.com',    MD5('Portal#123'), 'Fay',  'Fails',   'pfail@test.com',    'Staff',         'CRA', 'N', 'N', 2),
 (106, 'padmin@test.com',   MD5('Portal#123'), 'Ada',  'Admin',   'padmin@test.com',   'Administrator', 'IT',  'N', 'N', 0);

-- portal 화면에서 쌓인 실패 11건 (같은 IP, 방금) → 한도 10 초과
INSERT INTO user_login_fail (id, ip, fail_datetime)
SELECT 'someone@test.com', '10.0.0.3', DATE_FORMAT(NOW(), '%Y-%m-%d %H:%i:%s')
FROM (SELECT 1 n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6
      UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10 UNION ALL SELECT 11) t;

CREATE USER 'ctms_ro'@'%' IDENTIFIED BY 'ctms_ro';
GRANT SELECT ON epassc5_kcrn_portal.* TO 'ctms_ro'@'%';
FLUSH PRIVILEGES;
