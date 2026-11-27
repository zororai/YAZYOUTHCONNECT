# YAZYOUTHCONNECT

Java / Spring Boot rebuild of the **Youth Connect** backend API (originally Django + DRF).

The rebuild keeps **every endpoint path, request field and response shape** of the
Django API, so the existing mobile app and admin panel can switch to it without changes.

| | |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Security, Validation, Mail) |
| Database | MySQL (same tables/columns as the Django app); H2 for local runs |
| Auth | JWT Bearer tokens (`Authorization: Bearer <access>`) |
| API docs | Swagger UI via springdoc-openapi |

## Run it

Requirements: **JDK 17+**. Maven is not needed. The bundled wrapper (`mvnw`) downloads it.

### Quick start (no MySQL, embedded H2 database)

```bash
# Windows
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
# macOS / Linux
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

### With MySQL

Set the same environment variables the Django app used (see `.env.example`), then:

```bash
./mvnw spring-boot:run
```

The API listens on **http://localhost:8000** (override with `PORT`).

### First admin account

Django used `manage.py createsuperuser`. Here, set these before starting and a
superuser is created on startup if that email does not exist yet:

```bash
ADMIN_BOOTSTRAP_EMAIL=admin@example.com
ADMIN_BOOTSTRAP_PASSWORD=change-me
```

### Tests

```bash
./mvnw test
```

## Swagger / API docs

- Swagger UI: **http://localhost:8000/swagger-ui.html**
- OpenAPI JSON: http://localhost:8000/v3/api-docs

Groups in the top-right dropdown: *all*, *auth*, *mobile-app*, *admin-panel*.
To call protected endpoints, log in, copy `data.access`, click **Authorize** and paste it.

## Endpoints so far

| Method | Path | Auth |
|---|---|---|
| POST | `/api/v1/auth/register/` | public |
| POST | `/api/v1/auth/login/` | public |
| POST | `/api/v1/auth/admin-login/` | public |
| GET / PUT | `/api/v1/auth/profile/` | user |
| POST | `/api/v1/auth/change-password/` | user |
| POST | `/api/v1/auth/otp-verify/` | public |
| POST | `/api/v1/auth/send-otp/` | public |
| POST | `/api/v1/auth/reset-password/` | public |
| DELETE | `/api/v1/delete-account/` | user |

## Response format

Every endpoint returns the same envelope as the Django API:

```json
{ "success": true, "message": "...", "status_code": 200, "data": { } }
```

Paginated lists (`?page=1&page_size=10`, max 50):

```json
{ "success": true, "message": "Paginated results", "status_code": 200,
  "data": { "total_items": 42, "page_size": 10, "current_page": 1, "total_pages": 5, "records": [] } }
```

Errors: `{ "success": false, "message": "...", "status_code": 400 }`.

## Compatibility with the Django database

- Entities map to the **same table and column names** (`users_user`, `quote`, `course_module`, ...).
- Passwords use Django's `pbkdf2_sha256$...` format, so existing users keep their passwords.
- Uploaded files are stored as relative paths under `MEDIA_ROOT` and served at `/media/...`.
- When pointing at the existing production database, set `JPA_DDL_AUTO=none` (or `validate`).
- JWTs issued by the Django app are **not** accepted; users log in again once.

## Project layout

```
src/main/java/com/yaz/youthconnect
├── common/     Response envelope, errors, validators, pagination, request parsing, media storage
├── config/     Security, CORS, Swagger/OpenAPI, web config
├── integrations/ Email (SMTP + Thymeleaf templates), SMS (Twilio REST)
├── security/   JWT service + filter, Django-compatible password encoder
├── staff/      Staff members + per-module permissions
└── users/      Users, OTP, /api/v1/auth/* and /api/v1/delete-account/
```

## Build phases

The port is delivered in phases, each pushed as its own commit:

| Phase | Scope | Status |
|---|---|---|
| 1 | Foundation: project, config, Swagger, response envelope, errors, pagination, JWT security | ✅ |
| 2 | Users & auth: `/api/v1/auth/*`, email + SMS (Twilio) OTP | ✅ |
| 3 | Content: knowledge base, quotes, words, FAQs, helplines, social links, image upload | ⏳ |
| 4 | Quizzes & leaderboard, jobs, scholarships, NGO grants, services, dial-a-service, service locator | ⏳ |
| 5 | Courses, modules, course/module quizzes, progress, certificates, OpenAI chatbot & quiz generation | ⏳ |
| 6 | Device tokens, medication reminders + scheduler, Firebase push, dashboard, staff permissions, Docker | ⏳ |
