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

### Docker (API + MySQL)

```bash
cp .env.example .env   # fill in the values
docker compose up -d --build
```

The Django stack needed Redis, a Celery worker and Celery beat for medication reminders.
Here the reminder job runs inside the API every 5 minutes (`SCHEDULER_ENABLED=true`).
Push notifications use `firebase-credentials.json` (`FIREBASE_CREDENTIALS_PATH`).

### Tests

```bash
./mvnw test
```

## Swagger / API docs

- Swagger UI: **http://localhost:8000/swagger-ui.html**
- OpenAPI JSON: http://localhost:8000/v3/api-docs

Groups in the top-right dropdown: *all*, *auth*, *mobile-app*, *admin-panel*.
To call protected endpoints, log in, copy `data.access`, click **Authorize** and paste it.

## Endpoints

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
| GET | `/api/v1/details/` | user |
| POST | `/api/v1/quotes/bookmarks/{quote_id}/` | user |
| POST | `/api/v1/quotes/likes/{quote_id}/` | user |
| POST | `/api/v1/knowledge-base/topics/likes/{topic_id}/` | user |
| POST | `/api/v1/admin/upload-image/` | superuser |
| GET | `/api/v1/admin/users/` · `users/download-csv/` | admin: user_management |
| PUT/PATCH | `/api/v1/admin/users/{pk}/toggle-status/` | admin: user_management |
| GET · PUT | `/api/v1/admin/helplines/` · `helplines/update/` | admin: helpline_management |
| CRUD | `/api/v1/admin/knowledge-base/categories/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: knowledge_base |
| CRUD | `/api/v1/admin/knowledge-base/topics/` (+ `{category_id}/list/`, `{pk}/`, `{pk}/toggle-status/`) | admin: knowledge_base |
| CRUD | `/api/v1/admin/quotes/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: quote_management |
| CRUD | `/api/v1/admin/words/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: word_management |
| CRUD | `/api/v1/admin/faqs-categories/`, `/api/v1/admin/faqs/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: faq_management |
| GET | `/api/v1/admin/provinces/`, `districts/`, `provinces-with-districts/` | admin: service_locator |
| CRUD | `/api/v1/admin/service-locators/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: service_locator |
| GET | `/api/v1/quiz-categories/`, `/api/v1/questions/{category_id}/`, `/api/v1/leaderboard/` | user |
| GET / POST | `/api/v1/submit-score/` | user |
| GET | `/api/v1/jobs/`, `/api/v1/scholarships/`, `/api/v1/ngo-grants/` | user |
| POST | `/api/v1/jobs/bookmarks/{job_id}/` | user |
| GET | `/api/v1/services/` | user |
| GET / POST | `/api/v1/dial-a-service/` (`?date`, `?month`, `?year`) | user |
| GET | `/api/v1/admin/quiz/categories/` | admin: quiz_management |
| CRUD | `/api/v1/admin/quiz/question/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: quiz_management |
| CRUD | `/api/v1/admin/jobs/` (+ `{pk}/`, `{pk}/toggle-status/`, `trending/{pk}/toggle-status/`) | admin: opportunity_management |
| CRUD | `/api/v1/admin/scholarships/`, `/api/v1/admin/ngo-grants/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: opportunity_management |
| CRUD | `/api/v1/admin/services/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: dial_a_service |
| GET · DELETE | `/api/v1/admin/dial-service-requests/` · `{pk}/` | admin: dial_a_service |
| GET | `/api/v1/courses/`, `courses/{pk}/`, `courses/{course_id}/modules/` | user |
| GET | `/api/v1/courses/{course_id}/quiz/`, `/api/v1/modules/{module_id}/quiz/` | user |
| POST | `/api/v1/quiz/submit/` | user |
| GET | `/api/v1/courses/{course_id}/progress/`, `/api/v1/quiz/history/`, `/api/v1/course-status/` | user |
| POST | `/api/v1/courses/{course_id}/restart/` | user |
| GET | `/api/v1/certificates/`, `/api/v1/certificates/{certificate_id}/pdf/` | user |
| GET · DELETE | `/api/v1/chat/messages/` · `/api/v1/chat/delete/` | user |
| POST | `/api/v1/chatbot/message/` (`"stream": true` → `text/event-stream`) | user |
| CRUD | `/api/v1/admin/courses/` (+ `{pk}/`, `{pk}/toggle-status/`) | admin: course_management |
| CRUD | `/api/v1/admin/courses/{course_id}/modules/`, `/api/v1/admin/modules/{pk}/` (+ `toggle-status/`) | admin: course_management |
| POST | `/api/v1/device-tokens/` | user |
| DELETE | `/api/v1/device-tokens/delete/` | user |
| POST | `/api/v1/medication-reminders/` | user |
| GET / PUT / PATCH / DELETE | `/api/v1/medication-reminders/{pk}/` | user |
| GET | `/api/v1/medication-notifications/` (`?is_read`) | user |
| GET | `/api/v1/admin/dashboard/` (`?year`, `?chart_type`) | superuser |
| CRUD | `/api/v1/admin/staff/` (+ `{pk}/`, `{pk}/toggle-status/`) | superuser |
| GET | `/api/v1/admin/staff/permissions/` | staff |

"CRUD" = list (GET) + create (POST) on the collection; GET / PUT / PATCH / DELETE on `{pk}/`.
"admin: X" = superuser, or active staff with the X module permission for that HTTP method.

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
- Data the Django app managed only through Django admin (`/secret-admin/`) has no API here.
  Provinces, districts and quiz categories must already be in the database. On an empty database the
  helpline row and its four social links are created automatically.

## AI features (OpenAI)

Set `OPENAI_API_KEY`. The model defaults to `gpt-3.5-turbo` (what the Django app used); change it
with `OPENAI_MODEL`.

- **Health chatbot** (`/api/v1/chatbot/message/`): same system prompt, health-keyword scope check,
  content filter and 10-message context window as the Django service.
- **Quiz generation**: when a user opens a course (15 questions) or module (10 questions) quiz and
  fewer unseen questions are left, new ones are generated and stored. A user's seen-question history
  is cleared after 200 questions.

## Project layout

```
src/main/java/com/yaz/youthconnect
├── ai/         OpenAI client, health chatbot, quiz question generator
├── chat/       Chat + messages (one chat per user)
├── common/     Response envelope, errors, validators, pagination, DRF-style CRUD/search helpers, media storage
├── config/     Security, CORS, Swagger/OpenAPI, web config
├── courses/    Courses, modules, quizzes, attempts, progress, certificates (PDFBox)
├── content/    Helpline, knowledge base, quotes, words, FAQs (admin + app endpoints)
├── dialaservice/ Service categories, dial-a-service requests, admin email notification
├── integrations/ Email (SMTP + Thymeleaf templates), SMS (Twilio REST), Firebase Cloud Messaging
├── locations/  Provinces, districts, service locators
├── opportunities/ Jobs (+ pins), scholarships, NGO grants
├── quiz/       Quiz categories, questions, options, scores, leaderboard
├── reminders/  Device tokens, medication reminders + 5-minute scheduler, notifications
├── security/   JWT service + filter, Django-compatible password encoder, admin module permissions
├── staff/      Staff members, per-module permissions, admin dashboard
└── users/      Users, OTP, /api/v1/auth/* and /api/v1/delete-account/
```

## Build phases

The port was delivered in phases, each pushed as its own commit. All 104 endpoints of the
Django API are implemented with the same paths.

| Phase | Scope | Status |
|---|---|---|
| 1 | Foundation: project, config, Swagger, response envelope, errors, pagination, JWT security | ✅ |
| 2 | Users & auth: `/api/v1/auth/*`, email + SMS (Twilio) OTP | ✅ |
| 3 | Content: knowledge base, quotes, words, FAQs, helpline + social links, image upload, user management, provinces/districts, service locators, `/details/`, likes & bookmarks | ✅ |
| 4 | Quizzes & leaderboard, jobs, scholarships, NGO grants (+ pins), services, dial-a-service (+ admin email) | ✅ |
| 5 | Courses, modules, course/module quizzes (AI-generated), progress, certificates (PDF), OpenAI health chatbot | ✅ |
| 6 | Device tokens, medication reminders + scheduler, Firebase push, dashboard, staff management, Docker | ✅ |
