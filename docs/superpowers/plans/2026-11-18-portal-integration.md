# Portal ↔ CTMS 연동 (portal API) 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** CTMS 가 portal DB 에 직접 접근하지 않고 portal API 하나로 로그인·비밀번호·기간제 서명·양방향 자동 로그인을 처리한다.

**Architecture:** portal(PHP 8.1)에 `/api/ctms/<동작>` 진입점을 새로 두고, CTMS(Spring Boot)가 HMAC 서명 요청으로 한 방향만 호출한다. 로그인 판정은 portal 의 기존 규칙을 함수로 빼서 화면과 API 가 같은 코드를 쓴다. 서명은 CTMS 가 버전마다 BLOB 으로 한 번 저장하고, 보고서가 승인 시점의 버전을 가리킨다.

**Tech Stack:** Java 21, Spring Boot 3.3.5 (`RestClient`, JPA validate, JUnit 5 + Mockito + `MockRestServiceServer`), PHP 8.1–8.4 (PDO 서비스 클래스), MariaDB/MySQL, Docker(로컬 시험), Python 3 표준 라이브러리(E2E 스크립트).

**Spec:** `ctms_api/docs/superpowers/specs/2026-11-17-portal-integration-design.md` — 실행자는 이 계획과 함께 읽는다. 절 번호(§)는 설계 문서 기준.

## 2026-11-24 범위 변경 — 1단계: portal DB 읽기만 (사용자 결정)

아래 작업 0~13 보다 이 절이 먼저다. 사용자가 순서를 "연동 먼저, 나머지는 차례로" 로 정했다.

- **1단계 (지금):** 지금 배포된 방식대로 CTMS 가 portal DB 를 **직접 SELECT** 해서 로그인을 확인한다. portal API·portal 파일 수정 없음.
  - 개발 CTMS(kcrn-server)도 운영 portal DB 에 붙는다 → kcrn-server 에서 portal DB 로 나가는 접속(방화벽·cPanel Remote MySQL 허용 IP)이 필요하다 (사용자 작업).
  - **portal 쓰기는 모두 주석 처리** (`[portal 쓰기 보류 2026-11-24]` 로 검색): 실패 횟수 증가·잠금·실패 횟수 초기화·`user_login_fail` 기록·비밀번호 변경. 읽기는 그대로 — 사용자 조회, 잠김·탈퇴 확인, 같은 IP 의 최근 실패 건수.
  - 로그인 실패 문구는 남은 횟수 없이 `Invalid email or password.` 하나. portal 계정 비밀번호 변경은 400 `PORTAL_PASSWORD_CHANGE_DISABLED` ("portal 에서 변경"). CTMS 전용 계정 비밀번호 변경은 그대로.
  - 남는 위험: CTMS 로그인에는 실패 횟수 제한이 없다 (배포된 코드와 같은 상태). 사용자가 알고 보류함.
- **보류 (나중에 차례로):** 서명(작업 5·9·10), 자동 로그인(작업 6·11), portal 쓰기(실패 기록·잠금·비밀번호 변경, 작업 3·4·8). 다시 시작할 때 portal API 방식(아래 작업)으로 할지 다시 정한다.

## Global Constraints

- **portal 파일은 모두 운영 파일이다** (`epassphp/CLAUDE.md`). portal 쪽 단계는 **수정할 파일과 diff 를 먼저 보이고 사용자 승인을 받은 뒤에만** 파일을 고친다. 서버 반영(SFTP)·git 은 사용자가 한다. Claude 는 `epassphp` 에서 git commit/push 를 하지 않는다.
- **ctms_api 커밋은 사용자가 그 턴에 요청할 때만** 한다. 계획의 "커밋" 단계는 "사용자에게 커밋 여부를 묻는다"로 읽는다. 각 작업 시작 전에 `git fetch` + `git pull --ff-only` (막히면 멈추고 알린다).
- **portal DB 접속 정보(`BaseService.php`, `common_cron.php` 에 적힌 값)는 읽지도 쓰지도 않는다.** 로컬 시험은 `BaseService.php` 를 시험용 접속 값으로 바꾼 사본을 덮어 마운트한다 (Task 1).
- **시험 중 실제 메일 발송 금지.** 로컬 portal 컨테이너는 `PHPMailerService` 를 기록만 하는 가짜로 덮어 쓴다 (Task 1).
- portal 코드는 PHP 8.1 과 8.4 양쪽에서 돌아야 한다 (`epassphp/.claude/docs/php-compat.md` 의 portal 검사 `testVersion 8.1-8.4`). 새 라이브러리는 넣지 않는다.
- CTMS 에도 새 의존성을 넣지 않는다 (`RestClient` 는 spring-web, 이미지 판독은 JDK `ImageIO`).
- HMAC: `X-Ctms-Signature = hex(HMAC-SHA256(KEY, timestamp + "\n" + path + "\n" + hex(SHA256(body))))`, hex 는 소문자. `X-Ctms-Timestamp` 는 unix 초. 허용 오차 **±300초**. 비교는 `hash_equals`. 키는 32바이트 이상 무작위 값. 클라이언트 id 는 `ctms-live`, `ctms-dev`.
- 응답 봉투: 성공 `{"ok":true, ...필드}`, 실패 `{"ok":false,"error":"<CODE>","message":"..."}`.
- 자동 로그인 티켓: `bin2hex(random_bytes(32))` (64자), 유효 **60초**, 한 번만 사용.
- 서명 이미지: PNG 또는 JPEG, **1,048,576 바이트 이하**, 실제로 이미지로 읽혀야 한다.
- CTMS → portal 타임아웃: 연결 **3초**, 응답 **5초**.
- CTMS 는 `ddl-auto: validate` — 스키마를 바꾸면 `migrations/` SQL 과 `schema.sql` 을 함께 고친다.
- API 오류 문구는 기존 `ErrorCode` 처럼 영어로 쓴다. 사용자와의 대화·문서는 한국어.
- 프론트(`ctms_front`)는 다른 직원 담당이다. 프론트 코드는 고치지 않고 전달 문서만 쓴다 (Task 12).

## Review Focus

1. **portal 이 이미 기록한 실패를 CTMS 가 또 기록하는 경우** — 비밀번호가 틀리면(BAD_PASSWORD) portal `login` 이 그 자리에서 `user_login_fail` 에 남긴다. CTMS 가 최종 실패 뒤 `login/fail` 을 또 부르면 IP 제한이 두 배로 빨리 걸린다. `login/fail` 은 NOT_FOUND·REVOKED 일 때만 부른다. → Task 8 `AuthServiceTest.badPasswordIsNotRecordedTwice`
2. **같은 서명 버전을 동시에 저장하는 경우** — PM 두 명이 아니라 한 PM 이 두 보고서를 거의 동시에 승인하면 `(user_id, portal_file_idx)` UNIQUE 충돌이 난다. 500 이 아니라 이미 저장된 행을 써야 한다. → Task 9 `SignatureServiceTest.concurrentInsertReusesExistingVersion`
3. **티켓 재사용·경합·다른 클라이언트** — 같은 티켓을 두 번 쓰거나, 만료 뒤에 쓰거나, 개발 CTMS 가 운영용 티켓을 쓰면 실패해야 한다. → Task 6 E2E `ticket_*` 시나리오
4. **portal 이 JSON 이 아닌 것을 돌려주는 경우** — 라우팅이 틀려 로그인 화면 HTML(200)이 오거나, PHP fatal 로 빈 본문이 오면 CTMS 는 죽지 않고 "portal 응답 없음"(503)으로 처리해야 한다. → Task 7 `PortalApiClientTest.htmlResponseIsUnavailable`
5. **겉만 PNG 인 깨진 이미지·아주 큰 가로세로** — 헤더만 PNG 인 파일, 1MB 이하지만 가로세로가 수만 픽셀인 파일은 승인·등록 모두 거부해야 한다 (디코딩하다 메모리가 터지지 않게). → Task 9 `SignatureImageValidatorTest`

---

## 파일 구조

**portal (`epassphp/portal.epasssolutions.com/`)**

| 파일 | 할 일 |
|---|---|
| `api/ctms/.htaccess` (새) | 모든 요청을 `index.php` 로. `_` 로 시작하는 파일 직접 접근 거부 |
| `api/ctms/index.php` (새) | 라우터: 경로 → 동작 함수 |
| `api/ctms/_bootstrap.php` (새) | 세션 없는 초기화, 설정 읽기, HMAC·IP 검사, JSON 응답 헬퍼 |
| `api/ctms/_auth.php` (새) | `login`, `login/fail`, `password` |
| `api/ctms/_signature.php` (새) | `signature/current`, `signature/get`, `signature/register` |
| `api/ctms/_ticket.php` (새) | `ticket/issue`, `ticket/redeem` |
| `api/ctms/_config.sample.php` (새) | 설정 파일 견본 (값 없음) |
| `api/ctms/_sql/2026-11-18_ctms_sso_ticket.sql` (새) | 티켓 테이블 DDL, CTMS 메뉴 행 |
| `inc/login_function.php` (새) | `portalCheckLogin()`, `portalStartSession()`, `portalLoginParam()` |
| `loginProcess.php` | 위 함수를 쓰도록 바꾼다 (동작·문구 그대로) |
| `inc/service/User.php` | `insertUserLoginFail($id, $ip = "")`, `updateUserPasswordIfMatch()`, `updateUserSignature()` 추가 |
| `inc/common_function.php` | `getUserSignature()` 추가 |
| `inc/common.php` | 로그인 중이면 요청마다 `$_SESSION[USER_SIGNATURE]` 를 DB 값으로 갱신 |
| `inc/common_data.php` | `$c_pass_urls` 에 `'sso_ctms'` 추가 |
| `ctms.php` (새) | portal → CTMS 바로가기 (TO_CTMS 티켓 발급 후 새 창) |
| `sso_ctms.php` (새) | CTMS → portal 자동 로그인 (TO_PORTAL 티켓 사용) |
| 서버 전용 `/home/epassc5/config/ctms_api.php` | 실제 키·IP·목록. 저장소에 넣지 않는다 |

**CTMS (`ctms_api/`)**

| 파일 | 할 일 |
|---|---|
| `src/main/java/com/ctms/infrastructure/portal/PortalProperties.java` (새) | `portal.*` 설정 |
| `.../portal/api/PortalRequestSigner.java` (새) | HMAC 헤더 계산 |
| `.../portal/api/PortalApiClient.java` (새) | POST·봉투 해석·오류 분류 |
| `.../portal/api/PortalApiException.java` (새) | portal 이 `ok:false` 로 답한 경우 |
| `.../portal/PortalUserProvider.java` | 인터페이스 변경 (Task 8) |
| `.../portal/HttpPortalUserProvider.java` (새) | API 구현 |
| `.../portal/JdbcPortalUserProvider.java` | **삭제** |
| `.../portal/DisabledPortalUserProvider.java` | 새 인터페이스에 맞춤 |
| `.../portal/PortalSignatureProvider.java` (새), `HttpPortalSignatureProvider.java` (새), `DisabledPortalSignatureProvider.java` (새) | 서명 API |
| `src/main/java/com/ctms/domain/signature/**` (새) | `UserSignature`, `SignatureSource`, `UserSignatureRepository`, `SignatureImageValidator`, `SignatureService`, `SignatureController` |
| `domain/report/entity/Report.java`, `service/ReviewService.java` | 승인 시 서명 버전 기록, PDF 는 그 버전 사용 |
| `domain/user/entity/User.java`, `service/UserService.java`, `controller/UserController.java` | `sigImagePath`·예전 업로드 제거, `UserResponse.portalLinked` |
| `domain/user/service/AuthService.java`, `controller/AuthController.java` | 새 provider 흐름, `/sso`, `/portal-ticket` |
| `config/SecurityConfig.java` | `/api/auth/portal-ticket` 인증 필요, 서명 경로 |
| `common/exception/ErrorCode.java` | 새 코드 |
| `migrations/2026-11-18_user_signature.sql` (새), `schema.sql` | 서명 테이블, `report.approval_signature_id`, `user.sig_image_path` 삭제 |
| `src/main/resources/application.yml`, `.env.example`, `docker-compose.yml`, `README.md` | `PORTAL_DB_*` → `PORTAL_API_*` |
| `src/test/java/com/ctms/**` (새) | 단위 시험 |
| `e2e/portal/**` (새) | 로컬 portal 컨테이너 + 가짜 DB + E2E 스크립트 |
| `docs/front-handoff-portal-integration.md` (새) | 프론트 담당자 전달 문서 |

---

## Task 0: 방화벽 확인 (사용자 작업)

**Files:** 없음

- [ ] **Step 1: 사용자에게 두 서버에서 아래 명령을 실행해 달라고 요청한다**

```bash
curl -sS -o /dev/null -w '%{http_code}\n' --max-time 5 https://portal.epassedc.net/login
```

Expected: `200` (또는 `301`/`302`). `000`·시간 초과면 그 서버에서 portal 로 나가는 443 이 막힌 것이다 → 사용자가 열어 달라고 요청한다. kcrn-server(개발)와 회사서버(운영) 결과를 각각 기록한다.

- [ ] **Step 2: 두 서버의 바깥 공인 IP 를 기록한다** (`curl -s https://ifconfig.me`). portal 설정의 클라이언트별 허용 IP 로 쓴다.

이 작업은 Task 1~6 과 병행할 수 있다. Task 13(운영 반영) 전에는 끝나야 한다.

---

## Task 1: portal 로컬 시험 환경

portal 은 운영 서버만 있으므로 portal 소스를 그대로 마운트한 PHP 8.4 컨테이너와 가짜 DB 로 시험한다. portal 소스는 읽기 전용으로 마운트하고, 접속 정보·메일만 시험용 파일로 덮는다.

**Files:**
- Create: `ctms_api/e2e/portal/docker-compose.yml`
- Create: `ctms_api/e2e/portal/Dockerfile` (`epassphp/.claude/tools/php84/Dockerfile.84` 에서 `proxy.php` 줄을 뺀 것)
- Create: `ctms_api/e2e/portal/make-overlays.sh` — `BaseService.php` 사본을 만들어 접속 값 4줄(`DB_HOST`·`DB_USER`·`DB_PASSWORD`·`DB_NAME`)만 시험 값으로 바꾼다. **원본 값은 출력하거나 기록하지 않는다** (sed 로 그 줄 전체를 교체)
- Create: `ctms_api/e2e/portal/overlay/PHPMailerService.php` — 같은 클래스 이름·같은 public 메서드(실제 `public_html/libs/PHPMailerService.php` 에서 이름만 확인), 보내는 대신 `/tmp/mail.log` 에 한 줄씩 기록
- Create: `ctms_api/e2e/portal/schema.sql` — 가짜 portal DB: `user`, `file`, `user_login_fail`, `user_audit`, `user_session` 과 Task 6 의 `ctms_sso_ticket`, 그리고 로그인한 화면 요청 때 `inc/common.php` 가 읽는 테이블(메뉴·권한·조직·근무 계열). 범위는 로그인 뒤 `dashboard` 를 열어 `/var/log/php_errors.log` 에 PDO 오류가 없어질 때까지 채워 정한다. 열은 portal 코드가 쓰는 것만 (`portal-db-schema` 메모 기준, 날짜 열은 운영처럼 `varchar`)
- Create: `ctms_api/e2e/portal/seed.sql` — 시험 계정: `puser@test.com`(일반), `plock@test.com`(잠금 시험), `prevoked@test.com`(revoked=Y), `ptest@test.com`(ctms-dev 쓰기 허용 목록), `pslash@test.com`(역슬래시 비밀번호), `padmin@test.com`(role=Administrator — CTMS 관리자가 아님을 확인), `ppm@test.com`(CTMS 에서 PM 역할을 줄 승인자). 비밀번호는 `MD5('Portal#123')` 등 가짜 값
- Create: `ctms_api/e2e/portal/overlay/__session_probe.php` — **시험 컨테이너에만** 마운트하는 확인용 페이지. `inc/common.php` 를 포함하고 `{"loginIdx":…, "signature":…}` 를 JSON 으로 출력한다. portal 소스에는 넣지 않는다
- Create: `ctms_api/e2e/portal/config/ctms_api.php` — 시험용 설정 (Task 2 의 형식, `require_https => false`, 두 클라이언트 키는 시험용 무작위 값, 허용 IP 는 compose 네트워크 대역)
- Create: `ctms_api/e2e/portal/portal_api_test.py` — 서명 헬퍼 `signed_post(client, action, body)` 와 시나리오 묶음. 이후 Task 2~6 이 시나리오를 추가한다
- Create: `ctms_api/e2e/README.md` — 띄우기·돌리기·내리기 명령

컨테이너 배치: `/var/www/portal` ← `epassphp/portal.epasssolutions.com` (ro), `/var/www/public_html/libs` ← `epassphp/public_html/libs` (ro), 그 위에 `overlay/BaseService.php` → `/var/www/portal/inc/service/base/BaseService.php`, `overlay/PHPMailerService.php` → `/var/www/public_html/libs/PHPMailerService.php`, `config/ctms_api.php` → `/var/www/config/ctms_api.php`. DB 는 `mariadb:10.6`, 소켓 디렉터리를 공유 볼륨으로 PHP 컨테이너의 `/var/run/mysqld` 에 연결 (BaseService 가 `localhost` = 소켓으로 붙기 때문). DocumentRoot = `/var/www/portal`. 포트 `127.0.0.1:18090`.

- [ ] **Step 1: 위 파일을 만든다.** portal 소스는 건드리지 않는다.
- [ ] **Step 2: 환경을 띄우고 portal 화면이 뜨는지 확인한다**

Run: `cd ctms_api/e2e/portal && ./make-overlays.sh && docker compose up -d --build && curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:18090/login`
Expected: `200`

- [ ] **Step 3: 기존 portal 로그인이 가짜 DB 로 동작하는지 확인한다** (`portal_api_test.py` 의 `web_login_baseline` 시나리오: `POST /loginProcess` id=`puser@test.com` 비밀번호 틀림 → 본문에 `You have 4 attempt(s) remaining.`, DB `fail_count=1`. 맞는 비밀번호 → 본문에 `URL=dashboard`).

Run: `python3 e2e/portal/portal_api_test.py web_login_baseline`
Expected: `2/2 passed`. `/tmp/mail.log` 외에 메일이 나가지 않는다.

- [ ] **Step 4: 사용자에게 커밋 여부를 묻는다** (`ctms_api/e2e/`).

---

## Task 2: portal API 진입점·서버 간 인증

**Files:** Create `api/ctms/.htaccess`, `api/ctms/index.php`, `api/ctms/_bootstrap.php`, `api/ctms/_config.sample.php`. Test: `e2e/portal/portal_api_test.py` (`auth_*`).

**Interfaces:**
- Produces (portal, PHP):
  - 설정 파일 위치 `dirname(__DIR__, 3) . "/config/ctms_api.php"` (운영 = `/home/epassc5/config/ctms_api.php`). 형식:
    ```php
    return [
      'require_https' => true,
      'clients' => [
        'ctms-live' => ['key' => '', 'ips' => [], 'web_url' => 'https://ctms.epasssolutions.com', 'write_test_accounts_only' => false],
        'ctms-dev'  => ['key' => '', 'ips' => [], 'web_url' => 'https://ctms-dev.epasssolutions.com', 'write_test_accounts_only' => true],
      ],
      'test_accounts' => [],   // portal user.id (로그인 id) — ctms-dev 의 password·signature/register 허용
      'developers'    => [],   // portal user.id — portal 에서 개발 CTMS 바로가기를 보는 사람
    ];
    ```
  - `_bootstrap.php`: `ctmsApiBoot(): array` (인증된 클라이언트 `['id'=>..., ...설정]` 반환, 실패 시 응답하고 종료), `ctmsBody(): array`, `ctmsOk(array $fields = []): never`, `ctmsFail(string $code, string $message, int $status = 400): never`, `ctmsCanWrite(array $client, array $db_user): bool` (Task 4·5 에서 사용).
  - 라우팅: `index.php` 가 `REQUEST_URI` 경로에서 `/api/ctms/` 뒤를 동작 이름으로 본다. 표에 없는 동작은 404 `NOT_FOUND`. `POST` 가 아니면 405.
  - 오류 코드: `UNAUTHORIZED`(401), `FORBIDDEN_IP`(403), `HTTPS_REQUIRED`(403), `BAD_REQUEST`(400), `NOT_FOUND`(404), `INTERNAL`(500, 예외는 `error_log` 에만 남기고 내용은 응답하지 않음).

- [ ] **Step 1: 실패하는 시나리오를 쓴다** — `auth_ok`(올바르게 서명한 요청으로 표에 없는 동작 `nope` 호출 → 404 `NOT_FOUND`. 인증을 통과해야 나오는 응답이다), `auth_no_headers` → 401, `auth_bad_signature` → 401, `auth_stale_timestamp`(ts−301) → 401, `auth_future_timestamp`(ts+301) → 401, `auth_unknown_client` → 401, `auth_body_tampered`(서명 뒤 본문 변경) → 401, `auth_ip_not_allowed`(설정 `ips` 를 다른 대역으로 바꾼 클라이언트) → 403 `FORBIDDEN_IP`, `auth_get_method` → 405, `auth_underscore_file`(`GET /api/ctms/_bootstrap.php`) → 403 또는 404 이고 PHP 소스·오류가 본문에 없음.
- [ ] **Step 2: 돌려서 실패를 확인한다** — Run: `python3 e2e/portal/portal_api_test.py auth` / Expected: 404·HTML 로 FAIL.
- [ ] **Step 3: diff 를 사용자에게 보이고 승인받은 뒤 파일을 만든다.** `_bootstrap.php` 는 `inc/common.php` 를 **포함하지 않는다** — `date_default_timezone_set("America/New_York")` 뒤 `inc/common_data.php`, `inc/common_function.php` 만 포함 (세션·로그인 리다이렉트·메뉴 계산 없음). 본문은 `file_get_contents('php://input')` 원문으로 서명을 검사한 뒤에 `json_decode`. 서명 비교 전 헤더 누락·형식 오류도 401 로 같은 문구. `.htaccess` 는 `RewriteEngine On` + 존재하는 파일이어도 `index.php` 로 보내고, `<FilesMatch "^_">Require all denied</FilesMatch>`.
- [ ] **Step 4: 시나리오 통과 확인** — Run: `python3 e2e/portal/portal_api_test.py auth web_login_baseline` / Expected: 모두 PASS.
- [ ] **Step 5: PHP 호환 검사** — `epassphp/.claude/docs/php-compat.md` 의 phpcs 명령을 새 파일에 `testVersion 8.1-8.4` 로 돌린다. Expected: 오류 0.
- [ ] **Step 6: 사용자에게 알린다** — portal 파일은 사용자가 업로드한다. ctms_api 시험 파일 커밋 여부를 묻는다.

---

## Task 3: portal 로그인 판정 함수 분리 + `login`, `login/fail`

**Files:** Create `inc/login_function.php`, `api/ctms/_auth.php`. Modify `loginProcess.php`, `inc/service/User.php` (`insertUserLoginFail`), `api/ctms/index.php` (라우트 2개). Test: `portal_api_test.py` (`login_*`, `web_login_*`).

**Interfaces:**
- Produces (PHP):
  - `portalLoginParam(string $raw): string` — `getParam()` 과 같은 변환 `htmlspecialchars(stripslashes(trim($raw)))`.
  - `portalCheckLogin(string $id, string $password, string $ip, bool $recordUnknown): array` — `$id`·`$password` 는 `getParam`/`portalLoginParam` 을 거친 값. 반환 `['status' => 'SUCCESS'|'NOT_FOUND'|'REVOKED'|'LOCKED'|'BAD_PASSWORD'|'IP_BLOCKED', 'user' => $db_loginUser|null, 'remaining' => int]`. `loginProcess.php` 의 판정 순서·기록·메일을 그대로 옮긴다. `$recordUnknown=false` 면 NOT_FOUND·REVOKED 의 실패 기록과 revoked 관리자 메일을 하지 않는다 (§5.2). BAD_PASSWORD 는 항상 기록·카운트·잠금·잠김 메일.
  - `portalStartSession(array $db_loginUser, string $auditContent): bool` — `loginProcess.php` 93~125행(사용자 재조회, fail_count 0, `$_SESSION` 값, `userAudit`, `setUserSession`). 사용자 재조회 실패면 false.
  - `User::insertUserLoginFail($id, $ip = "")` — `$ip` 가 비면 지금처럼 `getIp()`.
  - API `login`: 요청 `{id, password, ip}` → `{ok:true, status, user?, remainingAttempts?}`. `user` = `{portalUserId, id, email, firstName, lastName, role, jobTitle}` (SUCCESS 일 때만, 이때 fail_count 를 0 으로). `remainingAttempts` 는 BAD_PASSWORD 일 때만 (0 = 이번에 잠김).
  - API `login/fail`: 요청 `{id, ip, reason}`, `reason` 은 `NOT_FOUND`|`REVOKED` 만 (그 외 400). `user_login_fail` 기록, REVOKED 면 `sendEmailLoginFailed($id, "$id is Revoke User.")`. 응답 `{ok:true}`.
  - API 처리 시 메일 본문의 IP 가 사용자 IP 가 되도록 `$GLOBALS['c_remote_addr'] = $ip` 를 먼저 설정한다.

- [ ] **Step 1: 실패하는 시나리오를 쓴다**
  - `login_success`: puser, 맞는 비밀번호 → `status=SUCCESS`, `user.portalUserId`·`user.id=="puser@test.com"`, DB `fail_count=0`.
  - `login_bad_password_counts`: plock 틀림 4회 → `remainingAttempts` 4,3,2,1; 5회째 → `remainingAttempts=0`, DB `locked='Y'`, `fail_count=5`, `user_login_fail` 5건, `/tmp/mail.log` 에 잠김 메일 1건. 6회째(맞는 비밀번호) → `LOCKED`, `user_login_fail` 그대로 5건.
  - `login_not_found_not_recorded`: 없는 id → `NOT_FOUND`, `user_login_fail` 0건 증가.
  - `login_revoked_not_recorded`: prevoked → `REVOKED`, 기록 0건, 메일 0건.
  - `login_fail_records`: `login/fail {reason: NOT_FOUND}` → 1건 증가. `{reason: REVOKED}` → 1건 + 관리자 메일 1건. `{reason: BAD_PASSWORD}` → 400.
  - `login_ip_blocked`: 같은 ip 로 `login/fail` 11번 → 다음 `login` (맞는 비밀번호) → `IP_BLOCKED`.
  - `login_trim_and_slash`: puser `"  Portal#123 "` → SUCCESS. pslash 저장 비밀번호가 `MD5('abcd')` 일 때 `"ab\\cd"` → SUCCESS (portal 화면과 같은 변환).
  - `web_login_regression`: `loginProcess` 로 같은 경우들(틀림 → 남은 횟수 문구, 5회째 → `$_fail_msg_F` 문구, 없는 id → `$_fail_msg_A` + **실패 기록 1건**(화면은 지금처럼 기록), revoked → `$_fail_msg_A` + 기록 1건 + 관리자 메일, 잠김 → `$_fail_msg_C`) 의 본문 문구와 DB 결과가 리팩터링 전과 같다.
- [ ] **Step 2: 돌려서 실패를 확인한다** (`web_login_regression` 은 리팩터링 전에 PASS 여야 한다 — 기준선. 먼저 돌려 PASS 를 확인해 둔다).
- [ ] **Step 3: diff 를 보이고 승인받은 뒤 구현한다.** `loginProcess.php` 는 상태 → 문구 대응과 화면 출력만 남기고 판정은 `portalCheckLogin($p_id, $p_password, $c_remote_addr, true)`, 세션은 `portalStartSession($db_loginUser, "")` 로 바꾼다 (기존 `userAudit("", "Login", idx)` 와 같은 기록이 되게).
- [ ] **Step 4: 통과 확인** — Run: `python3 e2e/portal/portal_api_test.py auth login web_login` / Expected: 모두 PASS.
- [ ] **Step 5: phpcs 8.1-8.4** (새 파일 + 바뀐 파일). Expected: 새 오류 0.
- [ ] **Step 6: 사용자에게 알린다** — `loginProcess.php` 는 운영 로그인 화면이므로 업로드 뒤 사용자가 운영에서 한 번 로그인해 확인할 것을 안내한다.

---

## Task 4: portal `password`

**Files:** Modify `api/ctms/_auth.php`, `api/ctms/index.php`, `inc/service/User.php`. Test: `portal_api_test.py` (`password_*`).

**Interfaces:**
- Produces:
  - `User::updateUserPasswordIfMatch($idx, $current_md5, $new_md5): int` — `UPDATE user SET password = :new WHERE idx = :idx AND password = :cur`, 바뀐 행 수.
  - API `password`: 요청 `{portalUserId, currentPassword, newPassword}` → `{ok:true, result}`; `result` = `CHANGED`|`CURRENT_PASSWORD_MISMATCH`|`ACCOUNT_UNAVAILABLE`.
    - 사용자 없음·`revoked='Y'`·`locked='Y'` → `ACCOUNT_UNAVAILABLE`.
    - `ctmsCanWrite` 가 false(ctms-dev 이고 `test_accounts` 에 없는 id) → 403 `FORBIDDEN_CLIENT`, 메시지 `"Only portal test accounts can be changed from the development CTMS."`.
    - 비교·저장 해시 = `MD5(stripslashes(trim(값)))` (로그인과 같은 결과). `newPassword` 가 `trim`/`stripslashes` 로 바뀌는 값이면 400 `BAD_REQUEST`.
    - 성공 시 `insertUserAudit(idx, "CTMS", "", "Password changed from CTMS", "UPDATE", "", "api/ctms/password", "")`.

- [ ] **Step 1: 실패하는 시나리오** — `password_changed`(ctms-live, puser → CHANGED, 이후 `login` 새 비밀번호 SUCCESS, 예전 비밀번호 BAD_PASSWORD), `password_mismatch`, `password_locked_account`(plock → ACCOUNT_UNAVAILABLE), `password_dev_forbidden`(ctms-dev, puser → 403 `FORBIDDEN_CLIENT`, DB 비밀번호 그대로), `password_dev_test_account`(ctms-dev, ptest → CHANGED), `password_whitespace_rejected`(`" New#Pass1"` → 400).
- [ ] **Step 2: 실패 확인.** — [ ] **Step 3: diff 승인 후 구현.** — [ ] **Step 4: 통과 확인** (`password` + 앞 시나리오 전부). — [ ] **Step 5: phpcs.** — [ ] **Step 6: 사용자에게 알린다.**

---

## Task 5: portal 서명 API + 세션 서명 갱신

**Files:** Create `api/ctms/_signature.php`. Modify `api/ctms/index.php`, `inc/service/User.php` (`updateUserSignature`), `inc/common_function.php` (`getUserSignature`), `inc/common.php`. Test: `portal_api_test.py` (`signature_*`, `web_signature_session`).

**Interfaces:**
- Produces:
  - 서명 JSON `{fileIdx:int, mime:"image/png"|"image/jpeg", registeredAt:"<ISO-8601, 오프셋 포함 — date('c', strtotime(file.create_dt))>", data:"<base64>"}`.
  - API `signature/current {portalUserId}` → `{ok:true, signature: 서명|null}`. `user.signature` 가 비었거나 `"0"` 이면 null. 가리키는 `file` 행이 `target='signature'` 이고 `target_idx = portalUserId` 일 때만 (아니면 null + `error_log`). 파일이 디스크에 없으면 null + `error_log`.
  - API `signature/get {portalUserId, fileIdx}` → 같은 형식. 그 사용자의 `target='signature'` 파일이 아니면 404 `NOT_FOUND`. (CTMS 는 지금 쓰지 않는다 — 설계 표에 있어 portal 에만 둔다.)
  - API `signature/register {portalUserId, mime, data}` → `{ok:true, signature}`. 검사: base64 디코드 성공, 1,048,576 바이트 이하, `finfo` 결과가 `image/png`|`image/jpeg` 이고 요청 `mime` 과 같음, `getimagesizefromstring` 성공. 아니면 400 `INVALID_IMAGE`. 사용자 없음·revoked → 404 `NOT_FOUND`. `ctmsCanWrite` false → 403 `FORBIDDEN_CLIENT` (메시지는 Task 4 와 같은 형식, "changed" 대신 서명). 저장: `$c_upload_path . uuid('file')` 에 쓰고 `File::insertFile("signature", idx, "signature_ctms.png|jpg", uuid, size, mime, idx)`, `User::updateUserSignature(idx, file_idx)`, 감사 기록 `"Signature registered from CTMS"`.
  - `User::updateUserSignature($idx, $file_idx): int`, `getUserSignature(): string` (로그인 사용자의 `user.signature`).
  - `inc/common.php`: `if(isLogin())` 블록의 `$_SESSION[LOGIN_ROLE] = getUserRole();` 다음 줄에 `$_SESSION[USER_SIGNATURE] = getUserSignature();` — 교육 기록 서명(`training_log_process.php` 164·231행, `training_log.php` 357·456행)이 수정 없이 최신 서명을 쓰게 된다 (§5.6).

- [ ] **Step 1: 실패하는 시나리오** — `signature_none`(서명 없는 puser → null), `signature_register_png`(ctms-live, 작은 PNG → fileIdx, DB `user.signature` 갱신, `file` 행 target='signature'), `signature_current_after_register`(방금 fileIdx·같은 바이트), `signature_versions_kept`(두 번 등록 → 첫 file 행·파일 그대로, current 는 두 번째), `signature_get_other_user`(다른 사용자 fileIdx → 404), `signature_register_invalid`(텍스트를 png 로 보냄 → 400, 1,048,577 바이트 → 400, mime 불일치 → 400), `signature_register_dev_forbidden`(ctms-dev, puser → 403, ptest → 성공), `web_signature_session`(서명 없는 puser 로 웹 로그인 → `__session_probe` 의 `signature` 가 `""` → 그 세션을 유지한 채 API 로 서명 등록 → 같은 쿠키로 `__session_probe` 다시 요청 → `signature` 가 새 fileIdx).
- [ ] **Step 2: 실패 확인.** — [ ] **Step 3: diff 승인 후 구현** (`inc/common.php` 는 모든 화면이 지나가는 파일임을 승인 요청에 적는다). — [ ] **Step 4: 통과 확인** (`signature` + 앞 시나리오 전부). — [ ] **Step 5: phpcs.** — [ ] **Step 6: 사용자에게 알린다.**

---

## Task 6: portal 자동 로그인 (티켓·`ctms.php`·`sso_ctms.php`)

**Files:** Create `api/ctms/_ticket.php`, `api/ctms/_sql/2026-11-18_ctms_sso_ticket.sql`, `ctms.php`, `sso_ctms.php`. Modify `api/ctms/index.php`, `inc/common_data.php` (`$c_pass_urls`), `e2e/portal/schema.sql`. Test: `portal_api_test.py` (`ticket_*`, `web_sso_*`).

**Interfaces:**
- Produces:
  - 테이블:
    ```sql
    CREATE TABLE ctms_sso_ticket (
      ticket     CHAR(64)    NOT NULL PRIMARY KEY,
      user_idx   INT         NOT NULL,
      direction  VARCHAR(10) NOT NULL COMMENT 'TO_CTMS / TO_PORTAL',
      client     VARCHAR(20) NOT NULL COMMENT 'ctms-live / ctms-dev',
      created_dt DATETIME    NOT NULL,
      expires_dt DATETIME    NOT NULL,
      used_dt    DATETIME    NULL,
      ip         VARCHAR(45) NULL COMMENT '발급 요청 사용자 IP (감사용)',
      KEY idx_ctms_sso_ticket_expires (expires_dt)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
    ```
    시각은 PHP 가 아니라 DB `NOW()` 로 넣고 비교한다 (`expires_dt = NOW() + INTERVAL 60 SECOND`).
  - 공통 PHP 함수 (`_ticket.php` 에 두고 `ctms.php`·`sso_ctms.php` 도 포함): `ctmsIssueTicket(int $user_idx, string $direction, string $client, string $ip): string`, `ctmsRedeemTicket(string $ticket, string $direction, ?string $client): ?array` (`UPDATE ... SET used_dt = NOW() WHERE ticket = :t AND direction = :d [AND client = :c] AND used_dt IS NULL AND expires_dt > NOW()` 가 1행일 때만 사용자 반환, 그 뒤 revoked·locked 면 null). 발급 때 `DELETE FROM ctms_sso_ticket WHERE expires_dt < NOW() - INTERVAL 1 DAY`.
  - API `ticket/issue {portalUserId}` → `{ok:true, ticket, expiresIn:60}` (direction TO_PORTAL, client = 호출 클라이언트). 사용자 없음·revoked·locked → 404 `NOT_FOUND`.
  - API `ticket/redeem {ticket}` → `{ok:true, user}` (`login` 의 user 형식). TO_CTMS 이고 client 가 호출 클라이언트와 같을 때만. 아니면 404 `TICKET_INVALID` (이유는 구분하지 않는다). 성공하면 `insertUserAudit(user_idx, "CTMS", "", "Signed in to CTMS (<client>)", "", "", "api/ctms/ticket/redeem", "")` (§5.1 감사).
  - `ctms.php` (로그인 필요 화면): `?target=dev` 이고 로그인 id 가 `developers` 에 있으면 client `ctms-dev`, 아니면 `ctms-live`. 티켓 발급 → `window.open("<web_url>/sso?ticket=…", "KCRN_CTMS")` 후 `history.back()` (`sop.php` 와 같은 모양). 티켓은 화면 로그에 남기지 않는다.
  - `sso_ctms.php` (`$c_pass_urls` 에 추가): `?ticket=` 을 TO_PORTAL 로 사용 처리 → `session_regenerate_id(true)` → `portalStartSession($db_loginUser, "Login from CTMS")` → `dashboard` 로. 실패하면 `login` 화면으로 보내고 `"This sign-in link is invalid or has expired. Please sign in."` 안내.
  - 메뉴: `_sql` 파일에 CTMS 메뉴 행 INSERT 문(기존 SOP 메뉴 행을 본떠 `ctms` 페이지)을 둔다. 실행은 사용자가 한다. 개발 CTMS 바로가기는 메뉴가 아니라 `ctms.php` 안에서 개발자에게만 "개발 서버로 열기" 링크로 보인다.

- [ ] **Step 1: 실패하는 시나리오** — `ticket_issue_and_portal_login`(ctms-live `ticket/issue` → `GET /sso_ctms?ticket=` → 응답이 `dashboard` 로 보냄, 그 쿠키로 `__session_probe` 의 `loginIdx` 가 그 사용자, `user_audit` 에 `Login from CTMS`), `ticket_reuse`(같은 티켓 두 번째 → login 으로), `ticket_expired`(DB 에서 `expires_dt` 를 과거로 바꾼 뒤 → 실패), `ticket_wrong_direction`(TO_PORTAL 티켓을 `ticket/redeem` → 404), `ticket_cross_client`(웹 `ctms.php` 로 ctms-live 용 TO_CTMS 발급 → ctms-dev 가 redeem → 404, ctms-live 가 redeem → user), `ticket_locked_user`(발급 뒤 locked=Y → redeem 실패), `ticket_parallel_redeem`(같은 티켓으로 동시 10요청 → 성공 정확히 1), `web_sso_ctms_requires_login`(로그아웃 상태 `ctms.php` → login 으로), `web_sso_dev_link_only_for_developers`.
- [ ] **Step 2: 실패 확인.** — [ ] **Step 3: diff 승인 후 구현.** DDL 은 사용자가 운영 DB 에 실행한다 (실행 순서: DDL → 파일 업로드). — [ ] **Step 4: 통과 확인** (portal 시나리오 전부). — [ ] **Step 5: phpcs.** — [ ] **Step 6: 사용자에게 알린다** (DDL·메뉴 SQL·업로드 목록).

---

## Task 7: CTMS portal API 클라이언트

**Files:** Create `infrastructure/portal/PortalProperties.java`, `infrastructure/portal/api/PortalRequestSigner.java`, `PortalApiClient.java`, `PortalApiException.java`. Modify `application.yml`. Test: `src/test/java/com/ctms/infrastructure/portal/api/PortalRequestSignerTest.java`, `PortalApiClientTest.java`.

**Interfaces:**
- Produces:
  - `@ConfigurationProperties("portal") record PortalProperties(boolean enabled, String webUrl, Api api)`, `record Api(String url, String key, String clientId, Duration connectTimeout, Duration readTimeout)`. yml: `portal.enabled: ${PORTAL_ENABLED:false}`, `portal.web-url: ${PORTAL_WEB_URL:https://portal.epassedc.net}`, `portal.api.url: ${PORTAL_API_URL:https://portal.epassedc.net/api/ctms}`, `portal.api.key: ${PORTAL_API_KEY:}`, `portal.api.client-id: ${PORTAL_API_CLIENT_ID:ctms-live}`, `connect-timeout: 3s`, `read-timeout: 5s`. `PortalApiClient` 빈은 `portal.enabled=true` 일 때만 만든다. `enabled=true` 인데 키가 32바이트 미만이면 기동 실패.
  - `final class PortalRequestSigner { PortalRequestSigner(String clientId, String key); HttpHeaders sign(String path, byte[] body, long epochSeconds); }`
  - `class PortalApiClient { JsonNode post(String action, Object body); }` — 성공이면 봉투 전체(`ok` 포함) 반환. 연결 실패·시간 초과·5xx·401·403(`FORBIDDEN_IP`)·JSON 아님·`ok` 필드 없음 → `PortalUnavailableException` (로그에 원인, 본문·티켓·비밀번호는 남기지 않음). `ok:false` 이고 4xx → `PortalApiException`.
  - `class PortalApiException extends RuntimeException { String code(); int status(); }`

- [ ] **Step 1: 실패하는 시험을 쓴다**
  - `PortalRequestSignerTest.matchesReferenceVector` — clientId `ctms-dev`, key `"k".repeat(32)`, path `/api/ctms/login`, body `{"id":"a"}`, ts `1763400000` → `X-Ctms-Signature` 가 Python `hmac.new(key, f"{ts}\n{path}\n{sha256(body).hexdigest()}".encode(), sha256).hexdigest()` 로 미리 계산해 시험에 상수로 박은 값과 같다. `X-Ctms-Client`·`X-Ctms-Timestamp` 값도 확인.
  - `PortalApiClientTest` (`MockRestServiceServer`): `okResponseReturnsEnvelope`, `failResponseThrowsApiException` (`{"ok":false,"error":"FORBIDDEN_CLIENT"}` 403 → code `FORBIDDEN_CLIENT`), `serverErrorIsUnavailable` (500), `unauthorizedIsUnavailable` (401), `htmlResponseIsUnavailable` (200 `text/html` 로그인 화면), `emptyBodyIsUnavailable`, `timeoutIsUnavailable` (응답 지연 → `ResourceAccessException` 경로), `signsActualPath` (요청 헤더의 서명이 `/api/ctms/ticket/issue` 경로 기준).
- [ ] **Step 2: 실패 확인** — Run: `./gradlew test --tests 'com.ctms.infrastructure.portal.api.*'` / Expected: 컴파일 실패.
- [ ] **Step 3: 구현.** 본문은 한 번 직렬화한 바이트로 서명하고 그 바이트를 그대로 보낸다 (다시 직렬화하면 해시가 달라진다).
- [ ] **Step 4: 통과 확인** — 같은 명령 / Expected: PASS.
- [ ] **Step 5: 사용자에게 커밋 여부를 묻는다.**

---

## Task 8: CTMS 로그인·비밀번호를 API 로 전환

**Files:** Modify `PortalUserProvider.java`, `DisabledPortalUserProvider.java`, `AuthService.java`, `ErrorCode.java`, `application.yml`, `.env.example`, `docker-compose.yml`. Create `HttpPortalUserProvider.java`. Delete `JdbcPortalUserProvider.java`. Test: `src/test/java/com/ctms/domain/user/service/AuthServiceTest.java`, `.../portal/HttpPortalUserProviderTest.java`, E2E `e2e/ctms_account_test.py`.

**Interfaces:**
- Consumes: `PortalApiClient.post`, `PortalApiException`, `PortalUnavailableException`.
- Produces (`PortalUserProvider` 새 모양):
  - `LoginResult authenticate(String loginId, String rawPassword, String clientIp)` — `LoginStatus` 에 `IP_BLOCKED` 추가. `isIpBlocked` 는 삭제.
  - `void recordLoginFailure(String loginId, String clientIp, LoginStatus reason)` — `reason` 은 NOT_FOUND·REVOKED 만. 예외를 밖으로 던지지 않는다 (로그만).
  - `PasswordChangeResult changePassword(long portalUserId, String current, String newPassword)` — `PasswordChangeResult` 에 `TEST_ACCOUNT_ONLY` 추가 (portal 403 `FORBIDDEN_CLIENT`).
  - `String issueSsoTicket(long portalUserId)`, `Optional<PortalUser> redeemSsoTicket(String ticket)` — Task 11 에서 사용. portal 404 `TICKET_INVALID` → `Optional.empty()`.
  - `record PortalUser(Long portalUserId, String loginId, String email, String firstName, String lastName, String portalRole, String jobTitle)` — `loginId` 추가 (portal `user.id`).
  - `ErrorCode.PORTAL_TEST_ACCOUNT_ONLY(403, "On the development server, only portal test accounts can make this change.")`.
  - `HttpPortalUserProvider` 는 `@ConditionalOnProperty(name="portal.enabled", havingValue="true")`.

`AuthService.login` 흐름 (§5.4, 응답은 2026-11-17 과 같게):
1. `authenticate` — `PortalUnavailableException` 이면 portalDown.
2. `IP_BLOCKED` → `LOGIN_IP_BLOCKED`(429). `SUCCESS` → 연결·활성 확인·토큰. `LOCKED` → `ACCOUNT_LOCKED`(423).
3. portal 에 연결 안 된 로컬 계정만 BCrypt 확인. 로컬 계정 없음 + portalDown → `PORTAL_UNAVAILABLE`(503).
4. 최종 실패: 상태가 NOT_FOUND·REVOKED 이고 portalDown 이 아닐 때만 `recordLoginFailure`. BAD_PASSWORD 는 부르지 않는다. 그다음 `badCredentials`.

- [ ] **Step 1: 실패하는 시험을 쓴다** (`AuthServiceTest`, Mockito — `UserRepository`, `PasswordEncoder`, `JwtTokenProvider`, `PortalUserProvider` mock)
  - `portalSuccessLinksAndIssuesToken`, `portalSuccessCreatesAccountWithoutRole`, `ipBlockedThrows429EvenForLocalAccount`, `lockedThrows423AndRecordsNothing`
  - `badPasswordIsNotRecordedTwice` — BAD_PASSWORD(remaining 3) → `BAD_CREDENTIALS` 문구 끝 `"You have 3 attempt(s) remaining."`, `verify(provider, never()).recordLoginFailure(any(), any(), any())`
  - `badPasswordLastAttemptSaysLocked` — remaining 0 → `ACCOUNT_LOCKED`, 문구 `LOCKED_NOW`
  - `notFoundThenLocalMatchSucceedsAndRecordsNothing`, `notFoundAndLocalMismatchRecordsNotFound` (`recordLoginFailure("x@y", ip, NOT_FOUND)` 1번), `revokedLinkedAccountRecordsRevoked` (linked 계정은 로컬 확인 안 함)
  - `portalDownLocalAccountStillLogsIn`, `portalDownPortalOnlyAccountGets503`
  - `changePasswordTestAccountOnlyMapsTo403` (`TEST_ACCOUNT_ONLY` → `PORTAL_TEST_ACCOUNT_ONLY`), 기존 비밀번호 변경 경우(불일치 400, ACCOUNT_UNAVAILABLE 423, 성공 시 `revokeTokens` 후 새 토큰)
  - `HttpPortalUserProviderTest` (`MockRestServiceServer`): 각 상태 JSON → `LoginResult` 대응, `login` 요청 본문에 `ip` 포함, `recordLoginFailure` 가 portal 500 에도 예외 없음, `password` 403 `FORBIDDEN_CLIENT` → `TEST_ACCOUNT_ONLY`.
- [ ] **Step 2: 실패 확인** — Run: `./gradlew test` / Expected: 컴파일 실패.
- [ ] **Step 3: 구현.** `JdbcPortalUserProvider` 와 Hikari 보조 DataSource 설정, `portal.datasource.*`, `PORTAL_DB_*` (yml·`.env.example`·`docker-compose.yml`) 를 지우고 `PORTAL_WEB_URL`·`PORTAL_API_URL`·`PORTAL_API_KEY`·`PORTAL_API_CLIENT_ID` 를 넣는다. `.env.example` 설명: 로컬은 `e2e/portal` 컨테이너 주소, 개발 서버는 `ctms-dev`, 운영은 `ctms-live`, 실제 키는 서버에서만.
- [ ] **Step 4: 단위 시험 통과** — Run: `./gradlew test` / Expected: PASS.
- [ ] **Step 5: E2E** — 2026-11-17 의 49개 시나리오 스크립트(`e2e/ctms_account_test.py`, JDBC 방식 시절 그대로 보관해 둔 것)에서 portal DB 직접 조회를 Task 1 가짜 DB 조회로 바꾸고, `e2e/portal` 컨테이너 + CTMS(`docker compose`, `PORTAL_ENABLED=true`, `PORTAL_API_URL=http://<portal 컨테이너>/api/ctms`, `PORTAL_API_CLIENT_ID=ctms-live`) 로 돌린다. 바뀐 기대값은 하나뿐: "F user_login_fail 5건" 은 그대로 5건, "G 11회 실패" 는 없는 계정이므로 `login/fail` 경로로 같은 결과. 추가 시나리오: `dev_client_password_forbidden` (CTMS 를 `ctms-dev` 로 다시 띄워 puser 비밀번호 변경 → 403, ptest → 200).
  Run: `python3 e2e/ctms_account_test.py` / Expected: 모두 PASS.
- [ ] **Step 6: 사용자에게 커밋 여부를 묻는다.**

---

## Task 9: CTMS 서명 저장 + 승인 + PDF

**Files:** Create `domain/signature/entity/UserSignature.java`, `SignatureSource.java`, `domain/signature/repository/UserSignatureRepository.java`, `domain/signature/service/SignatureImageValidator.java`, `SignatureService.java`, `infrastructure/portal/PortalSignatureProvider.java`, `HttpPortalSignatureProvider.java`, `DisabledPortalSignatureProvider.java`, `migrations/2026-11-18_user_signature.sql`. Modify `schema.sql`, `Report.java`, `ReviewService.java`, `ErrorCode.java`. Test: `src/test/java/com/ctms/domain/signature/**`, `ReviewServiceTest.java`.

**Interfaces:**
- Consumes: `PortalApiClient.post`, `PortalUnavailableException`.
- Produces:
  - `interface PortalSignatureProvider { Optional<PortalSignature> current(long portalUserId); PortalSignature register(long portalUserId, String mime, byte[] data); record PortalSignature(long fileIdx, String mime, OffsetDateTime registeredAt, byte[] data) {} }` — `register` 의 portal 403 `FORBIDDEN_CLIENT` → `BusinessException(PORTAL_TEST_ACCOUNT_ONLY)`, 400 `INVALID_IMAGE` → `BusinessException(SIGNATURE_INVALID)`.
  - `@Entity user_signature`: `id`, `user`(ManyToOne LAZY), `source`(`SignatureSource` PORTAL/LOCAL, `@Enumerated(STRING)`), `portalFileIdx`(Long, null 가능), `image`(`@Lob`, `columnDefinition="MEDIUMBLOB"`, LAZY), `mime`, `sha256`, `registeredAt`(`DATETIME(6)`), `BaseEntity` 상속.
  - `UserSignatureRepository`: `Optional<UserSignature> findByUserIdAndPortalFileIdx(Long userId, Long fileIdx)`, `Optional<UserSignature> findFirstByUserIdAndSourceOrderByRegisteredAtDescIdDesc(Long userId, SignatureSource source)`.
  - `SignatureImageValidator`: `String validate(byte[] data)` → `"image/png"`|`"image/jpeg"`, 아니면 `InvalidSignatureImageException`. 순서: 길이 0 또는 > 1,048,576 → 거부; 매직 바이트(PNG `89 50 4E 47 0D 0A 1A 0A`, JPEG `FF D8 FF`); `ImageIO` 의 `ImageReader` 로 **디코딩 전에** 가로·세로를 읽어 각 3000 이하 *(구현 판단 — 디코딩 폭탄 방지)*; 그다음 실제 디코딩 성공.
  - `SignatureService.resolveForApproval(User approver): UserSignature`
    - portal 연결: `current` → 없으면 `SIGNATURE_REQUIRED`; 있으면 `findByUserIdAndPortalFileIdx` 로 재사용, 없으면 검증(실패 시 `SIGNATURE_PORTAL_INVALID`) 후 저장. 저장 중 `DataIntegrityViolationException` 이면 다시 조회해 그 행을 쓴다. `PortalUnavailableException` → `PORTAL_UNAVAILABLE_RETRY`.
    - CTMS 전용: 최신 LOCAL → 없으면 `SIGNATURE_REQUIRED`.
  - `Report.approve(User pm, UserSignature signature)` — `approvalSignature`(ManyToOne LAZY, `approval_signature_id`) 기록. 기존 `approve(User)` 는 없앤다.
  - `ReviewService.approve`: 상태 검사(`report.approve` 안의 검사)를 먼저 통과할 수 있는지 확인한 뒤 서명을 구한다 — 승인할 수 없는 보고서 때문에 portal 을 부르지 않도록. `render` 는 `report.getApprovalSignature()` 의 `mime`·`image` 로 `data:<mime>;base64,...` 를 만들고, 없으면 빈 서명란 (개발 DB 의 예전 승인 보고서).
  - ErrorCode: `SIGNATURE_REQUIRED(400, "Register your signature before approving. Portal users: upload it in your portal profile.")`, `SIGNATURE_PORTAL_INVALID(400, "Your portal signature image cannot be used (PNG or JPEG, 1 MB or less). Please upload it again in your portal profile.")`, `SIGNATURE_INVALID(400, "Signature must be a PNG or JPEG image of 1 MB or less.")`, `SIGNATURE_NOT_FOUND(404, "No signature registered.")`, `PORTAL_UNAVAILABLE_RETRY(503, "The portal is not responding. Please try again shortly.")`.
  - 마이그레이션 (한 파일, 순서대로): `CREATE TABLE user_signature (... UNIQUE KEY uk_user_signature_portal (user_id, portal_file_idx), KEY idx_user_signature_user (user_id, source, registered_at), FK user)`; `ALTER TABLE report ADD COLUMN approval_signature_id BIGINT NULL COMMENT '승인 시점 서명 버전' AFTER approved_at, ADD CONSTRAINT fk_report_approval_signature FOREIGN KEY (approval_signature_id) REFERENCES user_signature (id)`; `ALTER TABLE user DROP COLUMN sig_image_path`. `schema.sql` 도 같게.

- [ ] **Step 1: 실패하는 시험을 쓴다**
  - `SignatureImageValidatorTest`: `acceptsSmallPng`, `acceptsSmallJpeg` (시험 안에서 `BufferedImage` 로 만든 바이트), `rejectsEmpty`, `rejectsOverOneMegabyte` (1,048,577), `rejectsGif`, `rejectsPngHeaderWithGarbage`, `rejectsHugeDimensionsWithoutDecoding` (헤더만 100000×100000 인 PNG — IHDR 만 손으로 만든 바이트, 시험이 1초 안에 끝남)
  - `SignatureServiceTest` (Mockito): `portalSignatureStoredOncePerVersion` (같은 fileIdx 로 두 번 → `save` 1번), `newPortalVersionStoresNewRow`, `portalNoSignatureRequiresRegistration`, `portalInvalidImageRejected`, `portalDownIsRetry503`, `localAccountUsesLatestLocal`, `localAccountWithoutSignatureRejected`, `concurrentInsertReusesExistingVersion` (`save` 가 `DataIntegrityViolationException` → 재조회 결과 반환)
  - `ReviewServiceTest`: `approveRecordsSignatureVersion`, `approveWithoutSignatureLeavesReportUnapproved` (예외 뒤 상태 그대로, 이력 기록 없음), `approveInvalidStatusDoesNotCallPortal`, `pdfUsesStoredVersionNotCurrent` (승인 뒤 provider 의 current 를 다른 이미지로 바꿔도 `render` HTML 의 base64 가 승인 때 이미지), `pdfOldApprovalWithoutSignatureRendersBlank`
- [ ] **Step 2: 실패 확인** — Run: `./gradlew test --tests 'com.ctms.domain.signature.*' --tests '*ReviewServiceTest'` / Expected: 컴파일 실패.
- [ ] **Step 3: 구현.** `ReviewService` 의 `StorageService` 서명 로딩은 지운다.
- [ ] **Step 4: 통과 확인** — Run: `./gradlew test` / Expected: PASS.
- [ ] **Step 5: 스키마 확인** — 로컬 CTMS DB 를 HEAD `schema.sql` 로 만든 뒤 `migrations/2026-11-17_user_token_version.sql`, `migrations/2026-11-18_user_signature.sql` 순서로 적용하고 앱을 띄운다. Expected: `ddl-auto: validate` 통과(기동 성공).
- [ ] **Step 6: 사용자에게 커밋 여부를 묻는다.**

---

## Task 10: CTMS 서명 등록·조회 API (예전 업로드 제거)

**Files:** Create `domain/signature/controller/SignatureController.java`. Modify `SignatureService.java`, `UserController.java`, `UserService.java`, `User.java`, `SecurityConfig.java`. Test: `SignatureServiceTest` (추가), `SignatureControllerTest.java` (`@WebMvcTest`).

**Interfaces:**
- Consumes: `PortalSignatureProvider.register/current`, `SignatureImageValidator.validate`.
- Produces:
  - `SignatureService.register(Long userId, byte[] data): UserSignature` — 검증 후 portal 연결이면 `register` 결과를 `(user, fileIdx)` 로 저장(이미 있으면 재사용), 아니면 LOCAL 저장(`registeredAt = now`). 포털 응답 없음 → `PORTAL_UNAVAILABLE_RETRY`.
  - `SignatureService.current(Long userId): Optional<SignatureImage>`, `record SignatureImage(String mime, byte[] data)` — portal 연결이면 portal `current`(저장하지 않음), 아니면 최신 LOCAL.
  - `PUT /api/users/me/signature` (multipart `file`, `@PreAuthorize("hasRole('PM')")` — 승인할 수 있는 역할은 지금 PM 뿐) → `{registeredAt}`.
  - `GET /api/users/me/signature` (PM) → 이미지 바이트, `Content-Type` = mime, `Cache-Control: no-store`. 없으면 404 `SIGNATURE_NOT_FOUND`.
  - 삭제: `POST /api/users/me/signature`, `UserService.uploadSignature`, `User.sigImagePath`·`updateSigImagePath`.
  - multipart 크기 제한: `spring.servlet.multipart.max-file-size: 2MB` (1MB 검사는 서비스에서, 초과 업로드가 500 이 되지 않게 — 초과 시 `SIGNATURE_INVALID` 400 으로 바꾸는 예외 처리기 확인).

- [ ] **Step 1: 실패하는 시험** — `registerPortalAccountUploadsToPortal`, `registerLocalAccountStoresLocal`, `registerDevForbiddenMapsTo403`, `currentPortalAccountReadsPortal`; `SignatureControllerTest`: `putRequiresPm` (CRA → 403), `putRejectsGif400`, `putOversizeIs400Not500`, `getReturnsImageWithMime`, `getNoneIs404`, `oldPostEndpointGone` (405 또는 404).
- [ ] **Step 2: 실패 확인.** — [ ] **Step 3: 구현.** — [ ] **Step 4: `./gradlew test` PASS.**
- [ ] **Step 5: E2E** — `e2e/ctms_signature_test.py`: PM(portal 연결, 가짜 DB 에 PM 역할 부여) 서명 없음 → 승인 400 `SIGNATURE_REQUIRED`; CTMS 로 서명 등록 → portal `user.signature` 바뀜(가짜 DB), 승인 200; portal 에서 서명 다시 등록(API 직접 호출) → 이미 승인한 보고서 PDF 의 서명 이미지 해시 그대로, 새로 승인한 보고서는 새 이미지; portal 컨테이너 정지 → 승인 503, 다시 켬. PDF 에서 이미지 비교는 `/api/reports/{id}/pdf` 대신 승인 보고서의 `approval_signature_id` → `user_signature.sha256` 을 DB 에서 비교해도 된다.
  Run: `python3 e2e/ctms_signature_test.py` / Expected: 모두 PASS.
- [ ] **Step 6: 사용자에게 커밋 여부를 묻는다.**

---

## Task 11: CTMS 자동 로그인 양방향

**Files:** Modify `AuthService.java`, `AuthController.java`, `SecurityConfig.java`, `UserController.java` (`UserResponse.portalLinked`), `ErrorCode.java`. Test: `AuthServiceTest` (추가), `AuthControllerTest.java` (`@WebMvcTest`), E2E `e2e/ctms_sso_test.py`.

**Interfaces:**
- Consumes: `PortalUserProvider.redeemSsoTicket/issueSsoTicket`, Task 8 의 `linkPortalAccount`·`requireActive`·`issueToken`.
- Produces:
  - `AuthService.loginWithSsoTicket(String ticket): String` — 티켓 형식(`^[0-9a-f]{64}$`) 아니면 portal 을 부르지 않고 `SSO_TICKET_INVALID`. `redeemSsoTicket` 빈 값 → `SSO_TICKET_INVALID`. 연결은 `findByPortalUserId` → 없으면 `findByEmail(portalUser.loginId())` → 없으면 생성 (비밀번호 로그인과 같은 함수). 비활성 → `USER_INACTIVE`. portal 응답 없음 → `PORTAL_UNAVAILABLE`.
  - `AuthService.issuePortalTicketUrl(Long userId): String` — 자기 계정의 `portalUserId` 만 사용. 없으면 `PORTAL_NOT_LINKED`. 반환 `portal.web-url + "/sso_ctms?ticket=" + ticket`.
  - `POST /api/auth/sso {ticket}` → `TokenResponse` (인증 불필요).
  - `POST /api/auth/portal-ticket` → `{url}` — `SecurityConfig` 에서 `/api/auth/**` permitAll **앞에** `.requestMatchers(HttpMethod.POST, "/api/auth/portal-ticket").authenticated()`. 역할 없는 portal 사용자도 쓸 수 있다.
  - `UserResponse` 에 `boolean portalLinked` (`portalUserId != null`) 추가.
  - ErrorCode: `SSO_TICKET_INVALID(401, "This sign-in link is invalid or has expired. Please sign in again.")`, `PORTAL_NOT_LINKED(400, "This account is not linked to the portal.")`.
  - 로그: 티켓 값은 남기지 않는다 (사용자 id 만).

- [ ] **Step 1: 실패하는 시험** — `ssoTicketLinksExistingAccount`, `ssoTicketCreatesAccountWithoutRole`, `ssoMalformedTicketSkipsPortal` (`verifyNoInteractions(provider)`), `ssoInvalidTicket401`, `ssoInactiveUser403`, `portalTicketUsesOwnPortalId`, `portalTicketForLocalAccount400`; `AuthControllerTest`: `portalTicketRequiresToken` (토큰 없이 401), `portalTicketWorksWithoutRole`, `ssoIsPublic`.
- [ ] **Step 2: 실패 확인.** — [ ] **Step 3: 구현.** — [ ] **Step 4: `./gradlew test` PASS.**
- [ ] **Step 5: E2E** — `e2e/ctms_sso_test.py`: portal 웹 로그인 → `ctms.php` 응답에서 티켓 추출 → CTMS `POST /api/auth/sso` 200 → 같은 티켓 두 번째 401; CTMS 로그인 → `POST /api/auth/portal-ticket` → 받은 url 로 portal 접속 → `dashboard` 200 (portal 세션 생김) → CTMS 로그아웃 뒤에도 portal 세션 유지, portal 로그아웃 뒤에도 CTMS 토큰 유지 (§2 비목표: single logout 없음); CTMS 전용 계정 `portal-ticket` 400.
  Run: `python3 e2e/ctms_sso_test.py` / Expected: 모두 PASS.
- [ ] **Step 6: 사용자에게 커밋 여부를 묻는다.**

---

## Task 12: 프론트 전달 문서 + README 정리

**Files:** Create `docs/front-handoff-portal-integration.md`. Modify `README.md` ("Roles & Login" 의 portal DB 설명 → portal API, 서명 절).

- [ ] **Step 1: 전달 문서를 쓴다** — §5.8 항목마다 엔드포인트·요청·응답·오류 코드와 화면 동작: `/sso` 페이지(`POST /api/auth/sso`, 실패 시 로그인 화면에 서버 메시지), 헤더 "Portal" 버튼(`portalLinked` 일 때만, `POST /api/auth/portal-ticket` → `window.location = url`), 프로필 비밀번호 변경(응답 새 토큰으로 교체, 403 `PORTAL_TEST_ACCOUNT_ONLY` 안내), 서명 보기·등록(`GET`/`PUT /api/users/me/signature`, PM 만, 예전 `POST` 제거), 승인 버튼 오류 문구(`SIGNATURE_REQUIRED`, `SIGNATURE_PORTAL_INVALID`, 503), 로그아웃 시 `POST /api/auth/logout`, 담당 CRA 선택지에서 `isActive:false` 제외, 로그인 오류는 서버 메시지 그대로(남은 횟수·423·429). `/sso` 는 Next.js 라우트이고 티켓은 주소창에서 곧바로 지울 것(`history.replaceState`).
- [ ] **Step 2: README 를 고친다.** — [ ] **Step 3: 사용자에게 전달 문서 경로를 알리고 커밋 여부를 묻는다.**

---

## Task 13: 운영 반영·portal DB 권한 회수 (사용자 작업, 체크리스트)

**Files:** 없음 (사용자 실행). Claude 는 순서와 명령을 안내하고 결과를 함께 확인한다. 회사서버·운영 DB 작업은 사용자가 승인하고 실행한다.

- [ ] **Step 1:** Task 0 완료 확인 (두 서버 → portal 443).
- [ ] **Step 2:** portal 서버에 `/home/epassc5/config/ctms_api.php` 작성 — 키 두 개(`openssl rand -hex 32` 로 각각), 허용 IP(Task 0 Step 2), `web_url`, 테스트 계정·개발자 목록. portal 에 테스트 계정 생성.
- [ ] **Step 3:** portal DB 에 `ctms_sso_ticket` DDL·CTMS 메뉴 SQL 실행 → portal 파일 업로드 → 운영 portal 로그인 화면으로 한 번 로그인(Task 3 리팩터링 확인), 서명 있는 화면(교육 기록) 확인.
- [ ] **Step 4:** CTMS 개발 서버 환경변수: `PORTAL_ENABLED=true`, `PORTAL_API_URL=https://portal.epassedc.net/api/ctms`, `PORTAL_API_CLIENT_ID=ctms-dev`, `PORTAL_API_KEY=<ctms-dev 키>`, `PORTAL_WEB_URL=https://portal.epassedc.net`; `PORTAL_DB_*` 삭제. CTMS DB 에 `migrations/2026-11-17_user_token_version.sql`, `2026-11-18_user_signature.sql` 순서로 실행 → 배포. 테스트 계정으로 로그인·비밀번호·서명·승인·자동 로그인 양방향 확인, 일반 계정 비밀번호 변경이 403 인지 확인.
- [ ] **Step 5:** 운영 CTMS 도 같은 순서 (`ctms-live`). 운영 배포는 사용자 승인 후.
- [ ] **Step 6:** CTMS 가 쓰던 portal DB 계정 권한 회수 (`REVOKE ... ON epassc5_kcrn_portal.* FROM '<ctms 계정>'@'<host>'` — 계정 이름은 사용자가 확인) → CTMS 재시작 후 로그인 확인.
- [ ] **Step 7:** `epassphp/docs/portal-todo-ctms.md` 갱신 — "CTMS 가 portal DB 에 쓰는 것" 절을 "CTMS 는 portal API 만 쓴다"로 바꾸고 4번(API)·7번(세션 서명) 완료 표시. §5.6 의 "함께 처리하면 좋은 것"(`/upload` 직접 접근 차단, 서명 업로드 형식 검사, 비밀번호 저장 버그)은 이 계획 범위 밖이며 그 문서에 그대로 남는다.
