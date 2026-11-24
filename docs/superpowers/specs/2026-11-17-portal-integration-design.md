# Portal ↔ CTMS 연동 설계 (portal API)

2026-11-17 · 대상: `ctms_api`(Java/Spring), `ctms_front`(Next.js), portal(`epassphp/portal.epasssolutions.com`, PHP)

## 1. 왜 하는가

CTMS 사용자는 대부분 KCRN portal 직원 계정을 쓴다. 지금은 CTMS 가 portal DB 를 JDBC 로 직접 읽고 쓴다 (`JdbcPortalUserProvider`). 여기에 기능 세 가지가 더 필요하다.

1. **자동 로그인:** portal 과 CTMS 사이를 다시 로그인하지 않고 오간다.
2. **서명:** 승인 PDF 서명은 portal 에 등록된 서명 이미지를 쓴다. portal 과 CTMS 어느 쪽에서 등록해도 양쪽에 반영된다.
3. **계정 처리 일원화:** 로그인 검증·실패 잠금·비밀번호 변경 규칙을 portal 한 곳에 둔다.

서명 이미지는 portal 웹서버 디스크에 있다. 그래서 어차피 portal 에 API 가 필요하고, 위 세 가지를 모두 그 API 로 처리한다.

## 2. 목표 / 비목표 / 실패 조건

**목표**
- portal 에서 로그인한 상태로 CTMS 에 들어간다(portal → CTMS). 반대로 CTMS 에서 portal 로도 들어간다(CTMS → portal).
- portal 과 CTMS 는 각자 로그인 화면을 유지한다.
- 서명은 **기간제**다. 등록한 서명은 바꿀 때까지 계속 쓰인다. 바꾸면 그 시점부터 승인하는 문서에만 새 서명이 들어간다. 이미 승인된 문서의 서명은 절대 바뀌지 않는다.
- 서명은 portal·CTMS 어느 쪽에서도 등록·변경할 수 있다.
- CTMS 는 portal DB 에 직접 접근하지 않는다. 현재 SELECT·UPDATE 권한도 회수한다.

**비목표**
- 한쪽에서 로그아웃하면 다른 쪽도 로그아웃되는 것 (single logout). 각자 세션을 유지한다.
- OIDC/SAML 같은 표준 SSO.
- portal 의 서명 저장 방식(파일)을 바이너리로 바꾸는 것.
- portal 역할로 CTMS 역할을 정하는 것. CTMS 역할은 따로 관리한다.
- portal 이메일 변경을 CTMS 로 동기화하는 것. portal 할 일(`epassphp/docs/portal-todo-ctms.md`)에 기록만 해 둔다.

**실패로 보는 경우** (동작은 해도 실패)
- 승인된 보고서의 PDF 서명이 나중에 바뀐다.
- 서명 없이 승인 기록이 남는다.
- 자동 로그인 티켓을 다시 쓸 수 있거나, 남의 계정으로 들어갈 수 있다.
- 서명 이미지가 로그인 없이 바깥에서 열린다 (CTMS 쪽).

## 3. 제약

- **도메인·서버·언어가 모두 다르다.**
  - portal: `https://portal.epassedc.net`, PHP, 세션 쿠키
  - CTMS 운영: `https://ctms.epasssolutions.com`, 회사서버 Apache → Docker
  - CTMS 개발: `ctms-dev.epasssolutions.com`, 회사서버 Apache → kcrn-server nginx → Docker
  - 브라우저 쿠키는 공유할 수 없다.
- **DB 서버.** portal DB 와 CTMS 운영 DB 는 같은 MariaDB 서버에 있다. CTMS 개발 DB 는 kcrn-server 안의 컨테이너(`ctms-db`)라 다른 서버다. 그래서 DB 로 주고받는 방식은 개발과 운영이 달라져 쓰지 않는다.
- **portal 은 운영 하나뿐이다** (개발 서버 없음, 2026-11-17 확인). CTMS 개발 서버도 운영 portal 을 부른다 → 5.7 의 개발용 제한.
- **CTMS 는 아직 운영 전**이다 (개발 기간). 운영 DB 에 승인된 보고서가 없으므로 기존 서명 이관은 하지 않는다.
- **네트워크.** 호출은 CTMS → portal 한 방향만 쓴다. kcrn-server 는 바깥으로 나가는 접속이 막혀 있어 `portal.epassedc.net:443` 을 방화벽에서 열어야 한다. 회사서버도 확인이 필요하다.
- **portal 의 로그인 규칙은 그대로 둔다** (`loginProcess.php`).
  - 같은 IP 에서 10분 안에 10회를 넘게 실패하면 차단한다.
  - 5회 연속 실패하면 잠근다 (`locked=Y`).
  - 비밀번호는 `MD5(stripslashes(trim()))` 로 비교한다.
  - 잠기면 메일을 보낸다.
- **portal 은 로그인하지 않은 요청을 로그인 화면으로 보낸다.**
  - `inc/common.php` 가 `isLogin()` 이 아니면 리다이렉트한다. 예외는 `$c_pass_urls` 에 있는 주소뿐이다.
  - 그래서 API 는 `inc/common.php` 를 포함하지 않는 별도 진입점으로 둔다.
- **portal 서명 저장 방식**
  - `user.signature` = `file.idx` 이고, 파일은 `/upload/<save_name>` 에 있다.
  - 서명을 바꾸면 file 행이 새로 추가되고, 예전 행과 파일은 남는다 → 이력이 이미 있다.
  - 교육 기록 서명은 서명할 때마다 파일을 복사한다.
- **CTMS 는 `ddl-auto: validate`** 다. 스키마를 바꿀 때는 `migrations/` 의 SQL 을 배포 전에 실행해야 한다.

## 4. 검토한 방법

| | 방법 | 장점 | 단점 |
|---|---|---|---|
| **A (선택)** | portal 에 CTMS 전용 API 하나를 두고 CTMS → portal 한 방향으로만 호출한다. 자동 로그인은 portal DB 에 남기는 일회용 티켓, 서버 간 인증은 HMAC 공유 키 | 방식이 하나. 방화벽은 한 방향만. 규칙·메일이 portal 한 곳에. CTMS 는 portal DB 권한이 필요 없음 | 자동 로그인 때 서버 간 호출이 한 번 더 |
| B | 자동 로그인은 보내는 쪽이 서명한 JWT 를 URL 로 넘기고, 나머지는 API | 자동 로그인 때 호출 없음 | 재사용 방지 목록이 양쪽에 필요. PHP 에 JWT 구현. 인증 방식이 둘 |
| C | 자동 로그인은 같은 DB 서버의 상대 스키마에 티켓을 쓰고 (SOP 방식), 서명은 API | 자동 로그인 호출 없음 | 방식이 둘. 서로의 DB 에 쓰기 권한. 개발 서버에서는 동작하지 않음 |

사용자가 **A** 를 골랐다 (2026-11-17).

## 5. 결정된 동작

### 5.1 서버 간 인증 (portal API)

- **진입점:** `https://portal.epassedc.net/api/ctms/<동작>`
  - PHP 파일 `portal.epasssolutions.com/api/ctms/*.php`. `.htaccess` 규칙대로 확장자는 생략한다.
  - `inc/common.php` 대신 API 전용 부트스트랩을 쓴다 (DB·서비스 클래스만 로드, 세션 없음).
- **요청 형식:** 모두 `POST`, `Content-Type: application/json`. 응답은 `{ "ok": true, ... }` 또는 `{ "ok": false, "error": "<CODE>", "message": "..." }`.
- **인증 헤더**
  - `X-Ctms-Client: <클라이언트 id>` — 키를 고르는 값 (예: `ctms-live`, `ctms-dev`). portal 은 id 별로 키·허용 IP 를 둔다 *(구현 판단)*
  - `X-Ctms-Timestamp: <unix 초>`
  - `X-Ctms-Signature: hex(HMAC-SHA256(KEY, timestamp + "\n" + path + "\n" + hex(SHA256(body))))`
  - 시각이 ±300초를 벗어나거나 서명이 틀리면 401.
  - 비교는 `hash_equals` 로 한다.
- **공유 키:** 32바이트 이상 무작위 값.
  - CTMS 환경변수 `PORTAL_API_KEY`, portal 은 웹 루트 밖 설정 파일에 둔다.
  - 개발(`ctms-dev`)과 운영(`ctms-live`) 키는 다르게 한다.
- **추가 방어:** portal API 는 CTMS 서버의 공인 IP 만 허용한다 (클라이언트 id 별 허용 목록, 설정값).
- **감사:** portal 은 자동 로그인과 비밀번호 변경을 `userAudit` 에 남긴다 (출처 "CTMS").

### 5.2 portal API 목록

| 동작 | 요청 | 응답 | 비고 |
|---|---|---|---|
| `login` | `{ id, password, ip }` | `{ status, user?, remainingAttempts? }` | `status` = SUCCESS / NOT_FOUND / REVOKED / LOCKED / BAD_PASSWORD / IP_BLOCKED. 판정·잠금·잠김 메일은 `loginProcess.php` 와 같다. `ip` 는 실제 사용자 IP (CTMS 가 넘김). **BAD_PASSWORD 만 그 자리에서 `user_login_fail` 에 기록**한다. NOT_FOUND·REVOKED 는 기록하지 않는다 — CTMS 전용 계정의 정상 로그인이 IP 실패로 잡히지 않도록 *(구현 판단)* |
| `login/fail` | `{ id, ip, reason }` | `{}` | CTMS 가 로컬 계정까지 확인한 뒤 최종 실패일 때만 호출. `user_login_fail` 기록. `reason=REVOKED` 면 portal 처럼 관리자 메일 *(구현 판단)* |
| `password` | `{ portalUserId, currentPassword, newPassword }` | `{ result }` | CHANGED / CURRENT_PASSWORD_MISMATCH / ACCOUNT_UNAVAILABLE |
| `ticket/issue` | `{ portalUserId }` | `{ ticket, expiresIn }` | CTMS → portal 자동 로그인용 |
| `ticket/redeem` | `{ ticket }` | `{ user }` | portal → CTMS 자동 로그인용. 한 번만 성공 |
| `signature/current` | `{ portalUserId }` | `{ signature: { fileIdx, mime, registeredAt, data(base64) } \| null }` | 지금 유효한 서명 |
| `signature/get` | `{ portalUserId, fileIdx }` | 같은 형식 | 그 사용자의 서명 파일일 때만 |
| `signature/register` | `{ portalUserId, mime, data(base64) }` | 같은 형식 | 새 file 행 + `user.signature` 갱신 |

`user` = `{ portalUserId, id, email, firstName, lastName, role, jobTitle }` (지금 `PortalUser` 와 같은 필드).

portal 쪽 구현 원칙: `loginProcess.php` 의 판정·세션 세팅, 프로필의 서명 저장을 **함수로 빼서** 기존 화면과 API 가 같은 코드를 쓴다.

### 5.3 자동 로그인 티켓

- **저장:** portal DB 의 새 테이블 `ctms_sso_ticket`
  - `ticket` 32바이트 무작위 hex (PK), `user_idx`, `direction` (TO_CTMS / TO_PORTAL), `client` (ctms-live / ctms-dev), `created_dt`, `expires_dt` (+60초), `used_dt`, `ip`
  - TO_CTMS 티켓은 그 티켓의 `client` 와 같은 클라이언트만 사용 처리할 수 있다. 운영용 티켓을 개발 CTMS 가 쓰거나 그 반대가 되지 않는다
- **사용 처리:** 조건부 UPDATE (`... WHERE used_dt IS NULL AND expires_dt > NOW()`) 로 한 번만 성공시킨다.
- **조회 차단:** 티켓 값은 URL 에만 잠깐 실리고 로그에 남기지 않는다. 사용된 티켓이나 만료된 티켓은 다시 조회해도 실패한다.
- **IP:** `ip` 는 감사용으로만 남기고 발급·사용 IP 일치는 강제하지 않는다. portal 은 외부 호스팅이고 CTMS 는 Apache → nginx → Docker 를 거쳐, 같은 사용자도 양쪽에서 IP 가 다르게 보일 수 있다. 60초·1회 제한으로 막는다 *(구현 판단)*

**portal → CTMS**
1. portal 메뉴 "CTMS" (`ctms.php`, `sop.php` 와 같은 자리) 가 로그인 사용자의 TO_CTMS 티켓을 만든다.
2. 새 창으로 `https://<CTMS>/sso?ticket=…` 를 연다.
3. CTMS 프론트 `/sso` 가 `POST /api/auth/sso { ticket }` 를 호출한다.
4. CTMS API 가 portal `ticket/redeem` 으로 사용자를 받는다.
5. 로그인 성공 때와 똑같이 CTMS 계정을 연결하거나 만들고 (역할 없음), 활성 여부를 확인하고, JWT 를 발급한다.
6. 프론트는 토큰을 저장하고 대시보드로 이동한다.

**CTMS → portal**
1. CTMS 헤더의 "Portal" 버튼 → `POST /api/auth/portal-ticket` (로그인 필요, portal 연결 계정만).
2. CTMS API 가 **자기 사용자의 `portalUserId`** 로 portal `ticket/issue` 를 호출한다 (다른 사용자 id 는 받지 않음).
3. 프론트가 `https://portal.epassedc.net/sso_ctms?ticket=…` 로 이동한다.
4. portal `sso_ctms.php` 가 TO_PORTAL 티켓을 사용 처리한다.
5. 계정이 revoked·locked 면 거부한다.
6. 맞으면 `loginProcess.php` 와 같은 세션을 만들고 대시보드로 보낸다.

- portal 에 연결되지 않은 CTMS 전용 계정에는 "Portal" 버튼이 보이지 않는다.
- 로그아웃은 각자 한다. 서로 알리지 않는다.

### 5.4 로그인·비밀번호 (CTMS)

- `PortalUserProvider` 인터페이스는 유지한다. `JdbcPortalUserProvider` 를 `HttpPortalUserProvider` (portal API 호출) 로 바꾼다.
  - `AuthService` 의 흐름은 그대로다: IP 차단 → portal 판정 → 로컬 계정 확인 → 최종 실패면 기록.
  - IP 차단 판정은 portal `login` 안에서 한다 (IP_BLOCKED). 최종 실패 기록은 `login/fail`. 인터페이스의 `isIpBlocked` 는 `login` 결과로 흡수하고, `recordLoginFailure` 는 `login/fail` 호출로 바뀐다.
- 2026-11-17 에 만든 동작(남은 횟수 안내, 423 잠김, 429 IP 차단, 비밀번호 변경 API, 토큰 세대)은 응답 형식을 포함해 그대로 유지한다.
- portal 이 응답하지 않으면:
  - portal 계정 로그인은 503.
  - CTMS 전용 계정은 그대로 로그인된다.
- 전환 뒤 CTMS 의 portal DB 계정 권한을 회수한다. 환경변수 `PORTAL_DB_*` 는 제거하고 `PORTAL_API_URL`, `PORTAL_API_KEY` 를 추가한다.

### 5.5 서명 (기간제)

**CTMS 저장 — 새 테이블 `user_signature`**

| 컬럼 | 설명 |
|---|---|
| `id` | PK |
| `user_id` | CTMS 사용자 |
| `source` | PORTAL / LOCAL |
| `portal_file_idx` | portal 서명 버전. LOCAL 이면 NULL. `(user_id, portal_file_idx)` UNIQUE |
| `image` | MEDIUMBLOB, 이미지 바이너리 |
| `mime` | image/png 또는 image/jpeg |
| `sha256` | |
| `registered_at` | 그 서명이 유효해진 시각 (portal 의 등록 시각 또는 CTMS 등록 시각) |
| `create_dttm` | |

- 같은 버전은 한 번만 저장한다 (승인마다가 아니라 버전마다).

**보고서 — `report.approval_signature_id`** (FK → `user_signature.id`, NULL 가능)

**승인 시**
- portal 연결 계정
  1. portal `signature/current` 를 호출한다.
  2. 없으면 승인 거부: "portal 프로필에서 서명을 먼저 등록하세요".
  3. 있으면 `(user, fileIdx)` 버전을 찾거나 새로 저장한다.
  4. `approval_signature_id` 에 기록한다.
- CTMS 전용 계정: 가장 최근 LOCAL 버전을 쓴다. 없으면 승인 거부.
- portal 이 응답하지 않으면 승인 거부 (503, 잠시 뒤 다시).
- 받은 이미지 검증: PNG/JPEG 만, 1MB 이하, 실제로 이미지로 읽혀야 한다. 아니면 거부하고 portal 에서 서명을 다시 올리라고 안내한다.

**PDF:** 언제 뽑든 `approval_signature_id` 의 이미지를 쓴다. 승인자의 현재 서명은 보지 않는다.

**CTMS 에서 서명 등록** — `PUT /api/users/me/signature` (multipart, PM·ADMIN 등 승인할 수 있는 역할)
- 같은 검증을 거친다.
- portal 연결 계정: portal `signature/register` 로 올리고, 돌려받은 버전을 `user_signature` 에 저장한다. portal 에서도 바로 그 서명이 쓰인다.
- CTMS 전용 계정: LOCAL 버전으로 저장한다.

**CTMS 에서 서명 보기** — `GET /api/users/me/signature` (현재 서명 이미지, portal 연결 계정이면 portal 기준)

**정리 대상**
- 기존 `POST /api/users/me/signature` 와 `user.sig_image_path` 를 없앤다. 운영 전이라 이관하지 않는다.
- 개발 DB 에 이미 승인된 보고서는 `approval_signature_id` 가 NULL 이고, PDF 서명란은 비어 나간다 (개발 데이터라 허용).

### 5.6 portal 쪽 변경

- API 진입점과 부트스트랩, `ctms_sso_ticket` 테이블, `ctms.php`(CTMS 바로가기), `sso_ctms.php`.
- `loginProcess.php` 의 판정과 세션 세팅을 함수로 분리한다.
- 서명할 때 세션 값(`$_SESSION[USER_SIGNATURE]`) 대신 DB 의 `user.signature` 를 읽는다 (교육 기록 등). CTMS 에서 바꾼 서명이 바로 반영되도록.
- 함께 처리하면 좋은 것 (`portal-todo-ctms.md`):
  - `/upload` 직접 접근 차단
  - 서명 업로드 형식 검사
  - 비밀번호 저장·비교 불일치 버그

### 5.7 개발 CTMS 가 운영 portal 을 쓸 때의 제한 *(구현 판단 — 실제 직원 계정 보호)*

portal 은 클라이언트 id 별 설정으로 아래를 지킨다.

| 동작 | ctms-live | ctms-dev |
|---|---|---|
| `login`, `login/fail`, `ticket/*`, `signature/current`·`get` | 허용 | 허용 (개발자가 자기 계정으로 확인) |
| `password` (비밀번호 변경) | 허용 | **테스트 계정 허용 목록만** |
| `signature/register` (서명 등록) | 허용 | **테스트 계정 허용 목록만** |

- 개발 CTMS 에서 비밀번호나 서명을 바꾸면 실제 직원의 portal 비밀번호·서명(교육 기록 서명에도 쓰임)이 바뀐다. 그래서 portal 에 테스트용 계정을 만들어 목록에 넣고 그 계정으로만 쓰기 기능을 확인한다.
- 로그인 실패 잠금은 개발에서도 실제 계정에 적용된다 (portal 규칙 그대로). 개발 테스트 때는 테스트 계정을 쓴다.
- portal → 개발 CTMS 바로가기는 portal 설정의 개발자 목록에 있는 사람에게만 보인다 (`ctms.php?target=dev`). 일반 직원에게는 운영 CTMS 바로가기만 보인다.

### 5.8 CTMS 프론트 변경 (프론트 담당자 작업)

- `/sso` 페이지: 티켓 → 토큰 → 대시보드. 실패하면 로그인 화면에 안내를 띄운다.
- 헤더 "Portal" 버튼 (portal 연결 계정만): 티켓을 받아 portal 로 이동한다.
- 프로필: 비밀번호 변경 (응답의 새 토큰으로 교체), 서명 보기·등록.
- 로그아웃 버튼에서 `POST /api/auth/logout` 를 호출한다.
- 담당 CRA 선택지에서 `isActive: false` 멤버를 제외한다.
- 로그인 에러는 서버 메시지를 그대로 표시한다 (남은 횟수, 잠김, IP 차단).

## 6. 구현하는 사람에게 맡기는 것

- 테스트 계정·개발자 목록을 portal 어디에 둘지 (설정 파일 또는 테이블).

- portal API 부트스트랩의 파일 구조.
- 기존 `BaseService` 를 재사용하는 방식.
- `HttpPortalUserProvider` 의 HTTP 클라이언트 선택 (Spring `RestClient` 권장). 타임아웃은 연결 3초 / 응답 5초 정도.
- 이미지 검증 세부 (최대 가로·세로 등).
- 마이그레이션 SQL 파일 이름과 순서.
- portal 쪽 PHP 테스트 방법. 로컬 PHP 컨테이너(`epass-php84` 등)를 활용한다.

## 7. 진행 순서 (제안)

0. 방화벽: kcrn-server·회사서버 → `portal.epassedc.net:443` 접속을 확인하고, 막혀 있으면 열어 달라고 요청한다.
1. portal API 와 티켓 테이블을 만든다. portal 은 운영뿐이므로 로컬 PHP 컨테이너 + portal DB 사본(가짜 데이터)으로 먼저 확인하고 운영 portal 에 올린다.
2. CTMS `HttpPortalUserProvider` 를 만든다. 로그인·비밀번호를 API 로 전환한다. 2026-11-17 에 만든 DB 직접 방식은 커밋 전이라 이 단계에서 대체한다.
3. 서명 (CTMS 테이블·승인·PDF·등록 + portal 서명 API).
4. 자동 로그인 양방향.
5. 프론트 화면.
6. portal DB 권한을 회수하고 `PORTAL_DB_*` 를 제거한다.
