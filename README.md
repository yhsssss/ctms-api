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

### Running the API without Docker

`./gradlew bootRun` (or IntelliJ's run button) reads `.env` from the working directory (`ctms_api/`) by itself —
`spring.config.import: optional:file:.env[.properties]`. Real environment variables still win over `.env`, so
servers are unaffected. Lines must be plain `KEY=VALUE` (no `export`, no quotes). Spring drops backslashes, so
leave server-only values with backslashes (`TRUSTED_PROXIES`) out of a local `.env`.
Keep `STORAGE_LOCAL_BASE_PATH` and `PDF_LOGO_PATH` relative (`./uploads`, `./branding/logo.png`, as in
`.env.example`): a container path such as `/app/uploads` cannot be created on a Mac and the app fails to start
("Storage directory initialization failed").
The app clock is fixed to `America/New_York` in `CtmsApplication` (stored timestamps match the servers even on a
PC in another time zone).

Pointing a local run at the **live** database (DB reachable via cPanel Remote MySQL or an SSH tunnel):

- check out the commit that is deployed — `ddl-auto: validate` refuses to start if the code expects columns the
  live DB does not have yet
- everything you save goes to live data
- do not upload files: attachments and signatures are written under the local `STORAGE_LOCAL_BASE_PATH` and the
  live server will not find them
- keep `DB_POOL_MAX=1` (the cPanel account has a connection limit) and set `DB_TIMEZONE=America/New_York`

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
| `study_site` | Study ↔ site assignment (many-to-many) + the site's assigned CRA, PI and CRC contact |
| `report_template` | Per study + report type, versioned, holds `header_config` |
| `template_section` | Sections inside a template |
| `template_question` | Questions inside a template (soft-deleted) |
| `template_question_field` | Input fields inside a question — 1..N, each with its own answer type |
| `question_bank` | Reusable question pool, importable into any template |
| `report` | Report instance (study + site + type + version) |
| `report_answer` | Answers — one row per question **field** |
| `report_attendee` | Visit attendees |
| `report_attachment` | Uploaded files |
| `report_history` | Audit trail — every status transition, who did it and when |

### Things worth knowing

**Sites are global, not owned by a study.**
`site` holds only the institution (name, address). It is linked to one or more studies through `study_site`,
and everything study-specific — site number, CRA, PI, CRC — lives there.

**Site number = selection, per study.**
`study_site.site_no` is the site's number inside one study (`01`, `02`, …) and is **nullable**:
- no number → the site is still a **candidate** (PSV stage). Only a PSV can be written for it.
- number assigned (`PATCH …/site-no`) → the site is **selected**. SIV / IMV / COV need a number
  (`SITE_NO_REQUIRED` otherwise).

A PSV ends without a number even if the site is selected later — PSV templates hide Site No. by default
(`siteInfo.siteNo: false` in their header config). `UNIQUE (study_id, site_no)` still prevents duplicates;
MySQL allows any number of `NULL`s.

`site.stage` (`CANDIDATE` → `OFFICIAL`, `PATCH /api/sites/{siteId}/promote`) only marks the institution record
as verified — it no longer gates reports. `status` (`active` / `inactive`) controls whether the site can be
assigned.

**One CRA per site, per study.**
The assigned CRA lives on `study_site.assigned_cra_id`, not on `site` — the same site can be used by several
studies with a different CRA in each. `uk_study_site(study_id, site_id)` means there is only one row per
study + site, so a site cannot have two CRAs; nothing stops one CRA from covering many sites. The column is
nullable: a site can be assigned to the study first and get its CRA later. Only a CRA already assigned as a
`study_member` of that study can be set (`CRA_NOT_STUDY_MEMBER` otherwise), and removing a member who still
holds sites is refused with `CRA_HAS_ASSIGNED_SITES`.
This column is what report write access is checked against — see *Who may write a report* under Step 7.

**Report numbering is per study + site + type.**
`UNIQUE (site_id, study_id, report_type, version_no)` — `version_no` is the sequence within that combination,
so a study with several sites gets independent numbering for each site.

**PSV and SIV: one per site, per study.**
A site is pre-study-visited and initiated once, so a second PSV or SIV for the same study + site is rejected
with `REPORT_ALREADY_EXISTS` (409). `IMV` and `COV` have no such limit — monitoring visits repeat. The limit
is enforced in the service *and* by a unique index on `report.single_visit_key`, a generated column that is
only non-`NULL` for PSV/SIV.

**Templates are versioned.**
`UNIQUE (study_id, report_type, version_no)`, with one `is_active` version per study + type. A new version can
copy sections and questions from any existing template, including one belonging to a different study.

**`report_template.header_config`** is a JSON blob deciding which header fields the rendered report shows
(`studyInfo` / `siteInfo` / `tripInfo` groups). Templates created without one fall back to the default in
`TemplateService.DEFAULT_HEADER_CONFIG`, where every field is `true`.

**A question is a bundle of input fields.**
`template_question` holds only the question text and its order. Every actual input lives in
`template_question_field`, and a question can have as many as it needs — that is how one question takes
several answers of different shapes, e.g. a `Y,N,N/A` dropdown *and* a free-text comment beside it.

Each field carries its own `answer_type`:

| `answer_type` | Input | Stored value |
| --- | --- | --- |
| `TEXT` | single-line text | the text |
| `TEXTAREA` | multi-line text | the text |
| `SINGLE_SELECT` | one choice | the chosen label |
| `MULTI_SELECT` | several choices | JSON array, e.g. `["Y","N/A"]` |
| `DATE` | date | `yyyy-MM-dd` |
| `NUMBER` | number | the number as text |

`field.response` is the comma-separated choice list and only applies to the two `*_SELECT` types — it is
forced to `NULL` for every other type, so a choice label can never contain a comma. Both questions and
fields are soft-deleted (`is_deleted = 1`) so existing `report_answer` rows keep resolving.

**`report_answer` keys on the field.** `UNIQUE (report_id, field_id)` with one `value` column — a question
with three fields yields three answer rows. Values are checked against the field's `answer_type` on every
save, but blanks pass: a draft is allowed to be partial. `is_required` is enforced only at submit
(`REQUIRED_ANSWER_MISSING`).

**Editing a question sends the whole field list.** `PUT /api/templates/questions/{id}` takes the full
`fields` array — entries with an `id` are updated, entries without one are added, and any existing field
missing from the array is soft-deleted. Ordering follows array position.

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
  "studyPopulation": "patient",
  "comments": null
}
```

---

### Step 3 — Register a Site (ADMIN / PM)

A site is created **without** a study and **without** a site code — it starts as a `CANDIDATE`.

PI / CRC are optional **defaults**. They are copied into `study_site` when the site is assigned to a study,
and from then on each study keeps its own copy (`PUT /api/studies/{studyId}/sites/{siteId}/contacts`).
Changing the defaults later does not touch studies the site is already assigned to.

```
POST /api/sites
```
```json
{
  "siteName": "Johns Hopkins Medical Center",
  "siteAddress": "1800 Orleans St, Baltimore, MD 21287",
  "piName": "Dr. Robert Hayes",
  "crcName": "Jane Doe",
  "crcPhone": "410-555-0100",
  "crcEmail": "jane.doe@example.com"
}
```

#### Mark as Official
Marks the institution record as verified. Does not affect which reports can be written.
```
PATCH /api/sites/{siteId}/promote
```

#### Other site endpoints
```
GET    /api/sites
GET    /api/sites/{siteId}
PUT    /api/sites/{siteId}            # siteName / siteAddress / default PI·CRC (omitted fields are cleared)
PATCH  /api/sites/{siteId}/status     { "status": "active" | "inactive" }
DELETE /api/sites/{siteId}            # blocked if assigned to a study or it has reports
```

---

### Step 4 — Assign Members and Sites to the Study (ADMIN / PM)

```
POST /api/studies/{studyId}/members/{userId}     # PM or CRA
POST /api/studies/{studyId}/sites/{siteId}       # site must be active
```
The site assignment accepts an optional body naming the CRA in charge and the site number:
```json
{ "craId": 3, "siteNo": null }
```
Leave `siteNo` out (or `null`) while the site is a candidate — that is the normal case at PSV.

#### Assign the Site Number (= selection)
```
PATCH /api/studies/{studyId}/sites/{siteId}/site-no
```
```json
{ "siteNo": "04" }
```
> Assigning a first number is always allowed, even after a PSV. Changing or clearing (`null`) an existing
> number is refused with `SITE_NO_LOCKED` once the site has SIV / IMV / COV reports in that study.
> `GET /api/studies/{studyId}/sites/next-no` suggests the next free number.

#### Assign the CRA in Charge of a Site
One CRA per site; the same CRA may cover several sites in the study. Send an empty body to clear it.
```
PATCH /api/studies/{studyId}/sites/{siteId}/cra
```
```json
{ "craId": 3 }
```
> The CRA must already be a study member (`POST /api/studies/{studyId}/members/{userId}`), otherwise
> `CRA_NOT_STUDY_MEMBER`. A member still holding sites cannot be removed from the study —
> reassign those sites first (`CRA_HAS_ASSIGNED_SITES`).

#### PI / CRC Contact of a Site
PI and CRC can differ per study, so they live on `study_site`, not on `site`. The body replaces all four
values — omitted fields are cleared.
```
PUT /api/studies/{studyId}/sites/{siteId}/contacts
```
```json
{
  "piName": "Dr. Robert Hayes",
  "crcName": "Jane Doe",
  "crcPhone": "410-555-0100",
  "crcEmail": "jane.doe@example.com"
}
```

```
GET    /api/studies/{studyId}/members
GET    /api/studies/{studyId}/sites          # includes assignedCraId / assignedCraName, piName, crc*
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
  "orderIndex": 1,
  "fields": [
    { "answerType": "SINGLE_SELECT", "response": "Y,N,N/A", "isRequired": true },
    { "fieldLabel": "Comment", "answerType": "TEXTAREA", "isRequired": false }
  ]
}
```
> `fields` is the list of inputs this question takes, in display order — one entry for a plain question,
> several to collect a choice and a narrative side by side. `response` is the choice list and is only read
> for `SINGLE_SELECT` / `MULTI_SELECT`; `fieldLabel` can be omitted when the question has a single input.
>
> The same body is used by `PUT /api/templates/questions/{questionId}`, where it **replaces** the field
> list: include a field's `id` to update it, leave `id` out to add it, and omit an existing field to
> soft-delete it. The response echoes each field back with its `id` and parsed `choices`.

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
{ "headerConfig": "{\"studyInfo\":{\"client\":true,\"protocolNo\":true,\"projectCd\":true,\"drug\":true,\"studyPopulation\":true},\"siteInfo\":{\"piName\":true,\"siteName\":true,\"siteNo\":true,\"siteAddress\":true},\"tripInfo\":{\"dateOfVisit\":true,\"typeOfVisit\":true,\"monitor\":true,\"coMonitor\":true,\"visitLocation\":true,\"visitAttendees\":true,\"sitePersonnel\":true}}" }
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
  "answerType": "SINGLE_SELECT",
  "response": "Y,N,N/A",
  "isRequired": true,
  "orderIndex": 1
}
```
> `reportType: null` marks the question as common to all report types.
> A bank item is always a **single** input — importing it creates a question with one field, which can
> then be extended in the template editor.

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
> The site must be assigned to the study (`SITE_NOT_ASSIGNED`). PSV can be written for a candidate site;
> SIV / IMV / COV need the site number first (`SITE_NO_REQUIRED`).
> `versionNo` is assigned automatically per study + site + report type.
> The report's CRA is the site's **assigned CRA**, not whoever sends the request — see below.

#### Save Draft
```
PUT /api/reports/{reportId}/draft
```
```json
{
  "visitDate": "2025-04-23",
  "visitEndDate": "2025-04-25",
  "visitType": "ON_SITE",
  "purpose": "Site Initiation Visit — ICF review and protocol training",
  "visitLocation": "Johns Hopkins Medical Center, Room 302",
  "nextVisitDate": "2025-06-01",
  "coMonitorId": null,
  "answers": [
    { "fieldId": 1, "value": "Y" },
    { "fieldId": 2, "value": "ICF v3.0 verified against the IRB approval letter." }
  ],
  "attendees": [
    { "organization": "Johns Hopkins Medical Center", "name": "Dr. Robert Hayes", "title": "PI" },
    { "organization": "Acme Pharma", "name": "Sarah Smith", "title": "CRA" }
  ]
}
```
> `answers` is a **list** of `{ fieldId, value }` — one entry per input field, *not* per question, so a
> question with two fields sends two entries. `fieldId` comes from `question.fields[].id` in the
> `GET /api/templates/for-report` response. A `MULTI_SELECT` value is a JSON array string
> (`"[\"Y\",\"N/A\"]"`), a `DATE` value is `yyyy-MM-dd`. Values are checked against the field's
> `answerType` (`ANSWER_VALUE_INVALID`), but blanks are accepted — a draft may be partial. Required
> fields are only enforced at submit (`REQUIRED_ANSWER_MISSING`).
> The detail response returns each answer as `{ questionId, fieldId, fieldLabel, value }` so the client
> can group them back under their question.
> `visitEndDate` makes the visit a date range; omit it (or send `null`) for a single-day visit —
> null clears a previously saved end date. An end date earlier than `visitDate` is rejected with
> `VISIT_DATE_RANGE_INVALID`.

#### Upload an Attachment
```
POST /api/reports/{reportId}/attachments      # multipart/form-data, field name: file
```

#### Submit for Review
```
POST /api/reports/{reportId}/submit
```

#### Who may write a report
Every write path — create, save draft, submit, delete, upload attachment — checks the CRA assigned to that
site in that study (`study_site.assigned_cra_id`, see Step 4):

| Actor | Rule |
|---|---|
| CRA | Only for sites they are assigned to. Anything else → `403 NOT_ASSIGNED_CRA` |
| PM / ADMIN | No restriction — they can write on behalf of the assigned CRA |

- A new report is always attributed to the **assigned CRA**, even when a PM creates it: `report.cra_id` is
  taken from `study_site`, never from the caller.
- A site with no assigned CRA cannot have reports created for it at all (`409 SITE_CRA_NOT_ASSIGNED`) —
  there would be nobody to attribute them to. Existing reports on such a site stay editable by PM / ADMIN.
- The check follows the *current* assignment, so handing a site to another CRA hands over its open drafts too.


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

## Roles & Login

A user carries **two** roles:

| | Owner | Values |
|---|---|---|
| `portal_role` | external portal | `Administrator` / `System Administrator` / `User` |
| `role` (CTMS) | see below | `ADMIN` / `PM` / `CRA` / `DM` / `VIEWER` — **nullable** |

CTMS permissions come from `role` alone. For portal users it is filled in automatically (2026-11-25), and an
administrator can override it:

| Column | Set by | Meaning |
|---|---|---|
| `auto_role` | each portal login | `role_mapping` result from portal role + job title. `NULL` for local accounts |
| `role_override` | CTMS administrator (`PUT /api/admin/users/{id}`) | Wins over `auto_role`. Choosing the same value as `auto_role`, or sending `role: null`, clears it (`NULL`) |
| `role` | both of the above | `role_override` if set, else `auto_role` — the only column permission checks read |

Mapping lives in the `role_mapping` table and is edited with SQL — no restart. CTMS reads it on every portal
login (no cache), so a change applies from each user's next login. To apply it to everyone at once, call
`POST /api/admin/role-mapping/recalculate` (ADMIN); it recomputes `auto_role` from the portal role and job title
CTMS stored at each user's last login, and leaves `role_override` alone. `GET /api/admin/role-mapping` lists the rows.

Rules: a `PORTAL_ROLE` row matching the portal role wins; otherwise a `JOB_TITLE` row matching the job title;
otherwise `VIEWER`. Leading/trailing/repeated spaces and case are ignored. A row with an unknown `match_field` or
role name is skipped with a warning in the log (login keeps working). Default rows (2026-11-25):

| `match_field` | `match_value` | `role` |
|---|---|---|
| `PORTAL_ROLE` | System Administrator, Administrator | `ADMIN` |
| `JOB_TITLE` | Project Manager, Project Associate, Project Assistant | `PM` |
| `JOB_TITLE` | CRA, CRA I, CRA II, CRA III | `CRA` |
| `JOB_TITLE` | Data Manager, Data Associate, Data Assistant, Data and STAT Manager, Data and STAT Associate | `DM` |

```sql
INSERT INTO role_mapping (match_field, match_value, role) VALUES ('JOB_TITLE', 'QA Manager', 'VIEWER');
UPDATE role_mapping SET role = 'CRA' WHERE match_field = 'JOB_TITLE' AND match_value = 'Project Associate';
DELETE FROM role_mapping WHERE match_field = 'JOB_TITLE' AND match_value = 'CRA I';
```

`VIEWER` has no permissions yet (what it may see is still to be decided), so it behaves like an unset role: the
user can log in, read `GET /api/users/me` and change their password, and nothing else.

> Requires `migrations/2026-11-25_user_role_mapping.sql` on existing databases. It keeps every role an
> administrator already gave as `role_override`; users with no role get the mapping on their next login.

### Login (portal first)

```
POST /api/auth/login
  ├ same IP failed > 10 times in 10 min (portal user_login_fail) → 429
  ├ portal account, password OK     → link / create the CTMS account, log in
  ├ portal account locked           → 423
  ├ portal account, wrong password  → 401 "Invalid email or password." (not counted — see below)
  └ not in the portal (or revoked)  → CTMS-only account? verify its BCrypt hash, else 401
```

The portal is the source of truth for portal accounts: their password, lock and fail count live in the
portal DB, and CTMS keeps no copy of the password (a random, unusable hash fills `password_hash`). The
password check mirrors the portal's `loginProcess.php` (MD5 after `trim` + `stripslashes`). The portal signs in
by login ID, but CTMS takes an email, so CTMS finds the portal account by `user.email` first (trimmed,
case-insensitive; the one non-revoked match), then by login ID (`user.id`). If several active portal accounts
share an email, email alone does not pick one.
`first_name` + `last_name` are joined into `name`; `portal_user_id`, `portal_role` and `job_title` are synced
on each login, and `auto_role` is recalculated (see the mapping above).

> **Portal integration phase 1 (2026-11-24): CTMS only reads the portal DB.** Writing fail counts, locks,
> `user_login_fail` rows and password changes is commented out (search `[portal 쓰기 보류 2026-11-24]`). CTMS
> respects locks and IP blocks recorded by the portal itself, but its own failed logins are not counted, so
> CTMS logins have no failure limit for now. Portal signatures and SSO are not part of phase 1.

Portal access is behind the `PortalUserProvider` interface — `portal.enabled` (env `PORTAL_ENABLED`) is `false`
by default, which leaves login working off CTMS accounts only, without failure limits. Both the live and the
development server set it to `true` and read the live portal DB. When enabled, the portal DB account needs
`SELECT` on `user` and `user_login_fail` only. The portal has no connection pool: CTMS opens a read-only
connection when it needs the portal (at login) and closes it right after, at most `PORTAL_DB_MAX_CONNECTIONS`
(default 1) at a time — further logins wait their turn for up to 5 s.

The CTMS DB pool is small on purpose — `DB_POOL_MAX` defaults to 1 and only the live server sets it to 2
and it keeps no idle connection: after `DB_IDLE_TIMEOUT_MS` (default 10 min) with no use the connection is
closed, and the next request opens a new one (`DB_POOL_MIN_IDLE` must stay 0 for that). The cPanel DB account
caps concurrent connections and the portal uses the same account.
Connect and query time are capped (`DB_SOCKET_TIMEOUT_MS`, default 60 s for CTMS; 3 s / 5 s for the portal) so a
stalled remote DB cannot hang requests. Behind two proxy hops whose middle one has a
public IP, set `TRUSTED_PROXIES` to that IP (regex) so the IP limit sees the real client address.

### Tokens, logout and password change

A JWT carries the user's token generation (`ver`), compared with `user.token_version` on every request.
Bumping it invalidates every token issued before — on logout, password change and deactivation. A deactivated
account is cut off immediately, and reactivating it does not revive old tokens.

```
POST /api/auth/logout                          # all of this user's sessions, every device
PUT  /api/users/me/password                    { "currentPassword", "newPassword" }  → { "accessToken" }
```

The password change updates `password_hash` for CTMS-only accounts. Portal accounts get `400` "Portal accounts
must change their password in the portal." while portal writes are on hold (phase 1). The new password must be 8–100 characters, differ from the current one, and contain no leading or
trailing whitespace or backslash (the portal login strips those). It returns a fresh token — replace the stored
one; every other session is logged out. A wrong current password answers `400`, not `401`.

> Requires `migrations/2026-11-17_user_token_version.sql` on existing databases (`ddl-auto: validate` refuses to
> start without the column). Tokens issued before it carry no `ver` and count as generation 0, so nobody is
> logged out by the upgrade.

---

## User Management (ADMIN)

```
POST /api/admin/users                        { "email", "password", "name", "role" }
PUT  /api/admin/users/{userId}               { "role" }   # applies at once; = auto role or null → override cleared
POST /api/admin/users/{userId}/deactivate    # also logs the user out everywhere
POST /api/admin/users/{userId}/activate
GET  /api/admin/users?role=CRA               # role optional — all users, inactive included
GET  /api/users?role=CRA                     # ADMIN / PM — assignable users, active only
GET  /api/users/me
PUT  /api/users/me/password                  # any logged-in user — see above
POST /api/users/me/signature                 # PM only, multipart/form-data
```
> `role` must be one of `ADMIN` / `PM` / `CRA` / `DM` / `VIEWER`; any other value is rejected with `400` listing the allowed
> values. Email and name cannot be changed — the name comes from the portal on each login, and a `name` sent
> to `PUT` is ignored. The new `role` takes effect on the user's next request (no re-login). Inactive users cannot
> be added to a study or put in charge of a site; study member lists still show them, with `isActive: false`.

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
