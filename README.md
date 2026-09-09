# CTMS API

Backend API for the Clinical Trial Management System (CTMS).

## Tech Stack

| | |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.3 |
| ORM | JPA (Hibernate) + MyBatis |
| Database | MySQL 8.4 |
| Auth | JWT (Bearer Token) |
| PDF | Playwright (Headless Chromium) |
| Deployment | Docker / Docker Compose |

---

## Getting Started

### Prerequisites
- Docker Desktop installed and running

### 1. Set up environment variables
```bash
cp .env.example .env
# Update JWT_SECRET in .env before deploying to production
```

### 2. Start the application
```bash
docker compose up -d
# Wait for DB to become healthy, then apply schema
docker exec -i ctms-db mysql -uctms_user -pctms_pass ctms < schema.sql
docker compose restart app
```

> JPA runs with `ddl-auto: validate`. If `schema.sql` and the entities disagree, the app refuses to start —
> re-apply `schema.sql` after every schema change.

### 3. Seed test accounts
```sql
INSERT INTO user (name, email, password_hash, role, is_active, create_dttm, create_user_id)
VALUES
  ('Admin',       'admin@ctms.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ADMIN', 1, NOW(6), 0),
  ('PM Johnson',  'pm@ctms.com',    '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'PM',    1, NOW(6), 0),
  ('CRA Smith',   'cra@ctms.com',   '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'CRA',   1, NOW(6), 0);
```
> All accounts use `password` as the default password.

---

## Test Accounts

| Email | Password | Role | Access |
|-------|----------|------|--------|
| admin@ctms.com | password | ADMIN | User management, study & site setup |
| pm@ctms.com | password | PM | Template management, report review & approval |
| cra@ctms.com | password | CRA | Report creation & submission |

---

## Data Model

Schema is managed manually in [`schema.sql`](schema.sql).

| Table | Purpose |
|---|---|
| `user` | Accounts (ADMIN / PM / CRA), PM signature image path |
| `study` | Study master |
| `study_member` | Study ↔ user assignment (PM / CRA) |
| `site` | Clinical site master — **study-independent** |
| `study_site` | Study ↔ site assignment (many-to-many) |
| `report_template` | Per study + report type, versioned, holds `header_config` |
| `template_section` | Sections inside a template |
| `template_question` | Questions inside a template (soft-deleted) |
| `question_bank` | Reusable question pool, importable into any template |
| `report` | Report instance (study + site + type + version) |
| `report_answer` | Answers to template questions |
| `report_attendee` | Visit attendees |
| `report_attachment` | Uploaded files |
| `report_review_log` | PM review actions & comments |

### Things worth knowing

**Sites are global, not owned by a study.**
`site.site_cd` is `UNIQUE` across the whole table (and `NULL` until the site becomes official) — it is *not*
unique per study. A site is linked to one or more studies through `study_site`.

**Site lifecycle: `stage` = `CANDIDATE` → `OFFICIAL`.**
A newly created site has no `site_cd` and starts as `CANDIDATE`. The code is assigned only when the site is
promoted to `OFFICIAL` (`PATCH /api/sites/{siteId}/promote`) — omit the code and the server suggests the next
`SITE-00N`. Reports can only be created for `OFFICIAL` sites.
`status` (`active` / `inactive`) is separate from `stage` and controls whether the site can be assigned.

**Report numbering is per study + site + type.**
`UNIQUE (site_id, study_id, report_type, version_no)` — `version_no` is the sequence within that combination,
so a study with several sites gets independent numbering for each site.

**Templates are versioned.**
`UNIQUE (study_id, report_type, version_no)`, with one `is_active` version per study + type. A new version can
copy sections and questions from any existing template, including one belonging to a different study.

**`report_template.header_config`** is a JSON blob deciding which header fields the rendered report shows
(`studyInfo` / `siteInfo` / `tripInfo` groups). Templates created without one fall back to the default in
`TemplateService.DEFAULT_HEADER_CONFIG`, where every field is `true`.

**Questions carry `response`, not a question type.**
`template_question.response` is a comma-separated choice list (e.g. `Y,N,N/A`); `NULL` means free text.
The old `question_type` / `options` columns are gone. Questions are soft-deleted (`is_deleted = 1`) so existing
`report_answer` rows keep resolving.

**`report_answer` stores both.** `response` holds the selected choice, `answer` holds free-text narrative —
a question can use either or both.

---

## API Flow

### Postman Setup
1. Create a **New Collection**
2. Go to Collection → **Authorization tab** → Type: `Bearer Token`
3. Paste the `accessToken` from the login response
4. For each request inside the collection, set Auth → `Inherit from parent`

---

### Step 1 — Login

```
POST /api/auth/login
```
```json
{
  "email": "admin@ctms.com",
  "password": "password"
}
```
Include the returned `accessToken` in all subsequent requests:
```
Authorization: Bearer {accessToken}
```

---

### Step 2 — Create a Study (ADMIN / PM)

```
POST /api/studies
```
```json
{
  "protocolNo": "PROTO-001",
  "title": "Phase III Oncology Study",
  "sponsor": "Acme Pharma",
  "projectCd": "PRJ-01",
  "drug": "Drug-X",
  "indication": "Non-Small Cell Lung Cancer",
  "studyPopulation": "non-healthy",
  "comments": null
}
```

---

### Step 3 — Register a Site (ADMIN / PM)

A site is created **without** a study and **without** a site code — it starts as a `CANDIDATE`.

```
POST /api/sites
```
```json
{
  "siteName": "Johns Hopkins Medical Center",
  "siteAddress": "1800 Orleans St, Baltimore, MD 21287",
  "piName": "Dr. Robert Hayes"
}
```

#### Promote to an Official Site
Assigns the site code. Send an empty body (or omit `siteCd`) to use the suggested next code.
```
PATCH /api/sites/{siteId}/promote
```
```json
{ "siteCd": "SITE-001" }
```
> `GET /api/sites/next-code` returns the suggested code without promoting.

#### Other site endpoints
```
GET    /api/sites
GET    /api/sites/{siteId}
PUT    /api/sites/{siteId}            # siteName / siteAddress / piName
PATCH  /api/sites/{siteId}/status     { "status": "active" | "inactive" }
DELETE /api/sites/{siteId}            # blocked if assigned to a study or it has reports
```

---

### Step 4 — Assign Members and Sites to the Study (ADMIN / PM)

```
POST /api/studies/{studyId}/members/{userId}     # PM or CRA
POST /api/studies/{studyId}/sites/{siteId}       # site must be active
```
```
GET    /api/studies/{studyId}/members
GET    /api/studies/{studyId}/sites
DELETE /api/studies/{studyId}/members/{userId}
DELETE /api/studies/{studyId}/sites/{siteId}
```
> `GET /api/users?role=CRA` lists candidates to assign.

---

### Step 5 — Create a Template (PM)
> Log in with the PM account.

```
POST /api/templates
```
```json
{
  "studyId": 1,
  "reportType": "SIV",
  "copyFromTemplateId": null
}
```
> `copyFromTemplateId` copies sections, questions and the header config from an existing template.
> `GET /api/templates/cross-study?reportType=SIV&excludeStudyId=1` lists copy sources from other studies.

#### Add a Section
```
POST /api/templates/{templateId}/sections
```
```json
{
  "sectionTitle": "Informed Consent",
  "orderIndex": 1
}
```

#### Add a Question
```
POST /api/templates/{templateId}/questions
```
```json
{
  "sectionId": 1,
  "label": "Was the latest ICF version verified?",
  "response": "Y,N,N/A",
  "orderIndex": 1,
  "isRequired": true
}
```
> `response` is the choice list. Omit it (or send `null`) for a free-text question.

#### Import Questions from the Question Bank
```
POST /api/templates/{templateId}/import-from-bank
```
```json
{ "questionBankIds": [1, 2, 3] }
```

#### Header Config
```
PATCH /api/templates/{templateId}/header-config
```
```json
{ "headerConfig": "{\"studyInfo\":{\"client\":true,\"protocolNo\":true,\"projectCd\":true,\"drug\":true,\"indication\":true,\"studyPopulation\":true},\"siteInfo\":{\"piName\":true,\"siteName\":true,\"siteNo\":true,\"siteAddress\":true},\"tripInfo\":{\"dateOfVisit\":true,\"typeOfVisit\":true,\"monitor\":true,\"coMonitor\":true,\"visitLocation\":true,\"visitAttendees\":true,\"sitePersonnel\":true}}" }
```

#### Versioning & other template endpoints
```
GET    /api/templates?studyId=1
GET    /api/templates/for-report?studyId=1&reportType=SIV   # sections + questions, used by CRA
POST   /api/templates/{templateId}/new-version              { "copyFromTemplateId": 5 }   # body optional
PUT    /api/templates/{templateId}/nickname                 { "nickname": "2025 revision" }
PUT    /api/templates/{templateId}/activate
DELETE /api/templates/{templateId}
GET    /api/templates/{templateId}/sections
PUT    /api/templates/sections/{sectionId}
DELETE /api/templates/sections/{sectionId}
GET    /api/templates/{templateId}/questions
PUT    /api/templates/questions/{questionId}
DELETE /api/templates/questions/{questionId}                # soft delete
```

---

### Step 6 — Question Bank (ADMIN / PM)

A reusable pool of questions, independent of any study.

```
GET    /api/question-bank?reportType=SIV     # reportType optional
POST   /api/question-bank
PUT    /api/question-bank/{id}
DELETE /api/question-bank/{id}
```
```json
{
  "reportType": "SIV",
  "sectionHint": "Informed Consent",
  "label": "Was the latest ICF version verified?",
  "response": "Y,N,N/A",
  "isRequired": true,
  "orderIndex": 1
}
```
> `reportType: null` marks the question as common to all report types.

---

### Step 7 — Write a Report (CRA)
> Log in with the CRA account.

#### Create a Draft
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
> The site must be assigned to the study and already promoted to `OFFICIAL` —
> otherwise `SITE_NOT_ASSIGNED` / `SITE_NOT_OFFICIAL`.
> `versionNo` is assigned automatically per study + site + report type.

#### Save Draft
```
PUT /api/reports/{reportId}/draft
```
```json
{
  "visitDate": "2025-04-23",
  "visitType": "ON_SITE",
  "purpose": "Site Initiation Visit — ICF review and protocol training",
  "visitLocation": "Johns Hopkins Medical Center, Room 302",
  "nextVisitDate": "2025-06-01",
  "coMonitorId": null,
  "answers": [
    { "questionId": 1, "response": "Y", "answer": "ICF v3.0 verified against the IRB approval letter." }
  ],
  "attendees": [
    { "organization": "Johns Hopkins Medical Center", "name": "Dr. Robert Hayes", "title": "PI" },
    { "organization": "Acme Pharma", "name": "Sarah Smith", "title": "CRA" }
  ]
}
```
> `answers` is a **list** of `{ questionId, response, answer }`. `response` is the selected choice,
> `answer` is free text — send whichever the question uses.

#### Upload an Attachment
```
POST /api/reports/{reportId}/attachments      # multipart/form-data, field name: file
```

#### Submit for Review
```
POST /api/reports/{reportId}/submit
```

#### Search / Read
```
GET /api/reports?studyId=1&siteId=1&reportType=SIV&status=SUBMITTED&craId=3   # all params optional
GET /api/reports/{reportId}
DELETE /api/reports/{reportId}
```

---

### Step 8 — Review & Approve (PM)
> Log in with the PM account.

#### View Pending Reports
```
GET /api/reports/pending
```

#### Add a Comment
```
POST /api/reports/{reportId}/review/comment
```
```json
{ "comment": "Please verify the ICF signature date on page 3." }
```

#### Request Revision
```
POST /api/reports/{reportId}/review/revision
```
```json
{ "comment": "Missing ICF signature — please revise and resubmit." }
```

#### Approve
```
POST /api/reports/{reportId}/review/approve
```

---

### Step 9 — Download PDF

Only available for `APPROVED` reports.
```
GET /api/reports/{reportId}/pdf
```
> The approving PM's signature image is rendered into the PDF —
> upload it first with `POST /api/users/me/signature` (multipart, field name `file`).

---

## User Management (ADMIN)

```
POST /api/admin/users                        { "email", "password", "name", "role" }
PUT  /api/admin/users/{userId}               { "name", "role" }
POST /api/admin/users/{userId}/deactivate
POST /api/admin/users/{userId}/activate
GET  /api/admin/users?role=CRA
GET  /api/users?role=CRA                     # ADMIN / PM — assignable users
GET  /api/users/me
POST /api/users/me/signature                 # PM only, multipart/form-data
```

---

## Report Status Flow

```
DRAFT → SUBMITTED → IN_REVIEW → APPROVED
                             ↘ REVISION_REQUESTED → SUBMITTED (resubmit)
```

| Status | Description |
|--------|-------------|
| DRAFT | CRA is drafting the report |
| SUBMITTED | Submitted to PM for review |
| IN_REVIEW | PM is reviewing |
| REVISION_REQUESTED | PM requested changes — returned to CRA |
| APPROVED | Approved by PM — PDF download available |

Transitions are enforced inside the `Report` entity; calling them out of order returns `REPORT_STATUS_INVALID`.

---

## Ports

| Service | Port |
|---------|------|
| API Server | 8080 |
| MySQL | 3306 |

---

# CTMS — Deployment Requirements

> One-page reference for server setup. For questions not covered here, contact Sunny (Heesun Yoon).

## Overview

| Component | Tech | Deployment |
|---|---|---|
| Frontend | Next.js 14 (TypeScript) | Docker container |
| Backend API | Java 21 / Spring Boot 3.3 | Docker container |
| Database | MySQL 8.4 | Docker container (persistent volume) |

All services are orchestrated with **Docker Compose** (`docker-compose.yml` in repo root).

## Server Prerequisites

- Docker Engine 24+ and Docker Compose v2
- Git (to pull the repo) or access to a container registry if we push images
- Recommended resources: **4 vCPU / 8 GB RAM / 50+ GB disk**
  - Note: the backend image includes **Playwright + headless Chromium** for PDF generation. This adds ~1 GB to the image size and spikes memory during PDF rendering — please don't undersize RAM.

## Network / Ports

| Port | Service | Exposure |
|---|---|---|
| 3000 | Next.js frontend | Internal only — behind reverse proxy |
| 8080 | Spring Boot API | Internal only — behind reverse proxy |
| 3306 | MySQL | **Never exposed externally.** Docker network only |

**Requested from server admin:**
- Reverse proxy (Nginx or equivalent) routing:
  - `/` → `localhost:3000`
  - `/api` → `localhost:8080`
- HTTPS certificate (Let's Encrypt is fine) on the chosen hostname
- Hostname / internal DNS entry for the app — TBD, please advise what's available
- Firewall: only 443 (and 80 for cert renewal) open externally

## Environment Variables & Secrets

Secrets are **not** in the Git repo. I will hand over a `.env` file through a secure channel (not Slack plaintext). Required variables:

```
# Database
MYSQL_ROOT_PASSWORD=
MYSQL_DATABASE=ctms
MYSQL_USER=
MYSQL_PASSWORD=

# Backend
SPRING_DATASOURCE_URL=jdbc:mysql://db:3306/ctms
SPRING_DATASOURCE_USERNAME=
SPRING_DATASOURCE_PASSWORD=
JWT_SECRET=
JWT_EXPIRATION_MS=

# Frontend
NEXT_PUBLIC_API_BASE_URL=
```

`.env` should live next to `docker-compose.yml` with permissions `600`.
