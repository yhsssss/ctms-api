# CTMS API

Clinical Trial Management System 백엔드 API

## 기술 스택

| 항목 | 기술 |
|------|------|
| Language | Java 21 |
| Framework | Spring Boot 3.3 |
| ORM | JPA (Hibernate) + MyBatis |
| DB | MySQL 8.4 |
| 인증 | JWT (Bearer Token) |
| PDF | Playwright (Headless Chromium) |
| 배포 | Docker / Docker Compose |

---

## 실행 방법

### 사전 요구사항
- Docker Desktop 설치 및 실행

### 1. 환경 변수 설정
```bash
cp .env.example .env
# .env 파일에서 JWT_SECRET 값 변경 (운영 환경)
```

### 2. 스키마 생성 및 앱 실행
```bash
docker compose up -d
# DB가 healthy 상태가 된 뒤 스키마 적용
docker exec -i ctms-db mysql -uctms_user -pctms_pass ctms < schema.sql
docker compose restart app
```

### 3. 테스트 계정 삽입
```sql
INSERT INTO user (name, email, password_hash, role, is_active, create_dttm, create_user_id)
VALUES
  ('Admin',   'admin@ctms.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ADMIN', 1, NOW(6), 0),
  ('PM Kim',  'pm@ctms.com',    '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'PM',    1, NOW(6), 0),
  ('CRA Lee', 'cra@ctms.com',   '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'CRA',   1, NOW(6), 0);
```
> 비밀번호는 모두 `password`

---

## 테스트 계정

| 이메일 | 비밀번호 | 역할 | 권한 |
|--------|----------|------|------|
| admin@ctms.com | password | ADMIN | 사용자 관리, 스터디/사이트 관리 |
| pm@ctms.com | password | PM | 템플릿 관리, 리포트 리뷰·승인 |
| cra@ctms.com | password | CRA | 리포트 작성·제출 |

---

## API 흐름

### Postman 설정
1. **New Collection** 생성
2. Collection → **Authorization 탭** → Type: `Bearer Token`
3. 로그인 후 받은 `accessToken` 붙여넣기
4. 이후 요청들은 Auth → `Inherit from parent` 선택

---

### 1단계 — 로그인

```
POST /api/auth/login
```
```json
{
  "email": "admin@ctms.com",
  "password": "password"
}
```
응답의 `accessToken`을 이후 모든 요청 헤더에 포함:
```
Authorization: Bearer {accessToken}
```

---

### 2단계 — 스터디 등록 (ADMIN / PM)

```
POST /api/studies
```
```json
{
  "protocolNo": "PROTO-001",
  "title": "Phase III Oncology Study",
  "sponsor": "Sponsor Inc",
  "projectCd": "PRJ-01",
  "drug": "Drug-X",
  "indication": "Oncology",
  "studyPopulation": "non-healthy"
}
```

---

### 3단계 — 사이트 등록 (ADMIN / PM)

```
POST /api/sites
```
```json
{
  "siteCd": "SITE-001",
  "siteName": "서울대학교병원",
  "siteAddress": "서울시 종로구 대학로 101",
  "piName": "김철수",
  "studyId": 1,
  "assignedCraId": 3
}
```

---

### 4단계 — CRA 배정 (ADMIN / PM)

```
POST /api/studies/{studyId}/cras/{craId}
```

---

### 5단계 — 템플릿 생성 (PM)
> PM 계정으로 로그인 후 진행

```
POST /api/templates
```
```json
{
  "studyId": 1,
  "reportType": "SIV"
}
```

#### 섹션 추가
```
POST /api/templates/{templateId}/sections
```
```json
{
  "sectionTitle": "ICF 관련",
  "orderIndex": 1
}
```

#### 질문 추가
```
POST /api/templates/{templateId}/questions
```
```json
{
  "sectionId": 1,
  "label": "ICF 버전 확인 여부",
  "questionType": "DROPDOWN",
  "options": "[\"확인\", \"미확인\", \"해당없음\"]",
  "orderIndex": 1
}
```

---

### 6단계 — 리포트 작성 (CRA)
> CRA 계정으로 로그인 후 진행

#### 리포트 생성 (Draft)
```
POST /api/reports
```
```json
{
  "studyId": 1,
  "siteId": 1,
  "reportType": "SIV",
  "visitType": "ON_SITE"
}
```

#### 임시저장
```
PUT /api/reports/{reportId}/draft
```
```json
{
  "visitDate": "2025-04-23",
  "visitType": "ON_SITE",
  "purpose": "Site Initiation Visit — ICF, 프로토콜 교육",
  "nextVisitDate": "2025-06-01",
  "coMonitorId": null,
  "answers": {
    "1": "확인"
  },
  "attendees": [
    { "organization": "서울대학교병원", "name": "김철수", "title": "PI" },
    { "organization": "Sponsor Inc", "name": "이영희", "title": "CRA" }
  ]
}
```

#### 제출
```
POST /api/reports/{reportId}/submit
```

---

### 7단계 — 리뷰 & 승인 (PM)
> PM 계정으로 로그인 후 진행

#### 리뷰 대기 목록
```
GET /api/reports/pending
```

#### 코멘트
```
POST /api/reports/{reportId}/review/comment
```
```json
{ "comment": "3페이지 ICF 날짜 확인 부탁드립니다." }
```

#### 반려
```
POST /api/reports/{reportId}/review/revision
```
```json
{ "comment": "ICF 서명 누락, 재작성 요청" }
```

#### 승인
```
POST /api/reports/{reportId}/review/approve
```

---

### 8단계 — PDF 다운로드

승인(approved) 상태 리포트만 가능
```
GET /api/reports/{reportId}/pdf
```

---

## 상태 흐름

```
DRAFT → SUBMITTED → IN_REVIEW → APPROVED
                              ↘ REVISION_REQUESTED → SUBMITTED (재제출)
```

| 상태 | 설명 |
|------|------|
| DRAFT | CRA 작성 중 (임시저장) |
| SUBMITTED | PM에게 리뷰 요청 제출 |
| IN_REVIEW | PM 검토 중 |
| REVISION_REQUESTED | PM이 수정 요청 → CRA 반환 |
| APPROVED | PM 승인 완료, PDF 다운로드 가능 |

---

## 포트 정보

| 서비스 | 포트 |
|--------|------|
| API 서버 | 8080 |
| MySQL | 3306 |
