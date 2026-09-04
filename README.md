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
  "studyPopulation": "non-healthy"
}
```

---

### Step 3 — Register a Site (ADMIN / PM)

```
POST /api/sites
```
```json
{
  "siteCd": "SITE-001",
  "siteName": "Johns Hopkins Medical Center",
  "siteAddress": "1800 Orleans St, Baltimore, MD 21287",
  "piName": "Dr. Robert Hayes",
  "studyId": 1,
  "assignedCraId": 3
}
```

---

### Step 4 — Assign a CRA to a Study (ADMIN / PM)

```
POST /api/studies/{studyId}/cras/{craId}
```

---

### Step 5 — Create a Template (PM)
> Log in with the PM account.

```
POST /api/templates
```
```json
{
  "studyId": 1,
  "reportType": "SIV"
}
```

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
  "questionType": "DROPDOWN",
  "options": "[\"Yes\", \"No\", \"N/A\"]",
  "orderIndex": 1
}
```

---

### Step 6 — Write a Report (CRA)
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

#### Save Draft
```
PUT /api/reports/{reportId}/draft
```
```json
{
  "visitDate": "2025-04-23",
  "visitType": "ON_SITE",
  "purpose": "Site Initiation Visit — ICF review and protocol training",
  "nextVisitDate": "2025-06-01",
  "coMonitorId": null,
  "answers": {
    "1": "Yes"
  },
  "attendees": [
    { "organization": "Johns Hopkins Medical Center", "name": "Dr. Robert Hayes", "title": "PI" },
    { "organization": "Acme Pharma", "name": "Sarah Smith", "title": "CRA" }
  ]
}
```

#### Submit for Review
```
POST /api/reports/{reportId}/submit
```

---

### Step 7 — Review & Approve (PM)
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

### Step 8 — Download PDF

Only available for `approved` reports.
```
GET /api/reports/{reportId}/pdf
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

---

## Ports

| Service | Port |
|---------|------|
| API Server | 8080 |
| MySQL | 3306 |
