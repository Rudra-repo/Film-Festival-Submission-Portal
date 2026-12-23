# Film Festival Submission Portal

A modular **Spring Boot 3 (Java 21)** REST API for managing film festival submissions, jury evaluations, final selection decisions, and in-app filmmaker notifications. Built following the SST Lab 02 specification first and extended cleanly through full authentication, RBAC, transactional publication, OpenAPI documentation, Testcontainers, Docker, and GitHub Actions CI.

---

## Features & User Roles

| Role | Capabilities |
|---|---|
| **FILMMAKER** | Self-registers via public endpoint, manages own profile, creates/edits/uploads poster for own `DRAFT` entries, submits films before festival deadlines, views own `PUBLISHED` decisions, and manages own in-app notifications. |
| **ORGANIZER** | Manages Lab 02 profiles/listings, creates/updates festivals, shortlists submitted entries, filters submissions with pagination, assigns reviewers, reads all jury reviews, records `DRAFT` decisions, and publishes decisions transactionally. |
| **REVIEWER** | Views only their assigned films, submits and updates scores (1–10) and notes before decision publication. Cannot modify reviews after publication or access other reviewers' work. |

Key engineering guarantees:
- **Exact Lab 02 preservation** (`/api/profiles`, `/api/listings`, required DTOs, `findByEmailIgnoreCase`, `findDistinctByTag`, `findByOwner_Id`, case-insensitive exact tag search, documented PUT/PATCH semantics).
- **Stateless JWT + BCrypt security** with endpoint-level (`@PreAuthorize`) and service-level IDOR ownership checks. Filmmaker `ownerId` inputs are never trusted — ownership is derived from the JWT.
- **Transactional decision publication** using `@Transactional` + `PESSIMISTIC_WRITE` row locking (`SELECT ... FOR UPDATE`), locking all jury reviews and creating exactly one notification atomically. Duplicate publication returns `409 Conflict` without creating duplicate notifications.
- **Flyway schema management (`V1`–`V6`)** with `spring.jpa.hibernate.ddl-auto: validate` (never `update`).

---

## Technology Stack

- **Language & Runtime:** Java 21 (Temurin)
- **Framework:** Spring Boot `3.5.16` (Web, Validation, Data JPA, Security, Actuator)
- **Authentication:** JJWT `0.12.6` (HS256), BCrypt
- **Database & Migrations:** MySQL 8.4, Flyway (`flyway-core`, `flyway-mysql`), Hibernate 6.6
- **API Docs:** Springdoc OpenAPI / Swagger UI `2.8.17`
- **Testing:** JUnit 5, Spring Boot Test, MockMvc, Spring Security Test, H2 (MySQL mode), Testcontainers (MySQL 8.4)
- **Packaging & CI:** Maven Wrapper (`./mvnw`), multi-stage Docker, Docker Compose, GitHub Actions

---

## Architecture & Project Structure

Layered modular monolith (`Controller → Service → Repository → Entity`), with strict DTO boundaries (no JPA entities returned from controllers).

```text
edu.sst.filmfestivalsubmissionportal
├── FilmFestivalSubmissionPortalApplication.java
├── config/       SecurityConfig, OpenApiConfig, WebConfig, JwtProperties,
│                 CorsProperties, BootstrapUserInitializer, DevSampleDataInitializer
├── controller/   AuthController, FilmmakerProfileController, FilmEntryController,
│                 FestivalController, ReviewAssignmentController, JuryReviewController,
│                 DecisionController, NotificationController
├── service/      AuthService, FilmmakerProfileService, FilmEntryService, FestivalService,
│                 FileStorageService, LocalFileStorageService, ReviewAssignmentService,
│                 JuryReviewService, DecisionService, NotificationService, TagUtils
├── repository/   JPA repositories for all domain entities
├── entity/       FilmmakerProfile, FilmEntry, Festival, User,
│                 ReviewAssignment, JuryReview, Decision, Notification
├── dto/          request/ and response/ records (separate from entities)
├── security/     JwtService, JwtAuthenticationFilter, CustomUserDetailsService,
│                 UserPrincipal, CurrentUserService, RestAuthenticationEntryPoint,
│                 RestAccessDeniedHandler
├── exception/    GlobalExceptionHandler, ApiErrorResponse, custom exceptions
└── enums/        UserRole, EntryStatus, FestivalStatus, AssignmentStatus,
                  DecisionOutcome, DecisionPublicationStatus, NotificationType
```

---

## Database Schema & Flyway Migrations

Migrations live under `src/main/resources/db/migration/`:

| Version | File | Summary |
|---|---|---|
| V1 | `V1__baseline.sql` | Baseline migration |
| V2 | `V2__create_lab02_tables.sql` | `filmmaker_profile`, `filmmaker_profile_tags`, `film_entry`, `film_entry_tags` |
| V3 | `V3__festival_and_submission_workflow.sql` | `festival` table; submission fields & status on `film_entry` |
| V4 | `V4__create_users_and_auth.sql` | `users` table with unique email and optional 1:1 `profile_id` |
| V5 | `V5__create_assignments_and_reviews.sql` | `review_assignment` (`UNIQUE(entry_id, reviewer_id)`), `jury_review` (`UNIQUE(assignment_id)`, `CHECK score 1..10`) |
| V6 | `V6__decisions_and_notifications.sql` | `jury_review.locked`/`locked_at`, `decision` (`UNIQUE(entry_id)`), `notification` (`UNIQUE(decision_id, recipient_id)`) |

```mermaid
erDiagram
    FILMMAKER_PROFILE ||--o| USERS : "linked account"
    FILMMAKER_PROFILE ||--o{ FILM_ENTRY : owns
    FESTIVAL ||--o{ FILM_ENTRY : contains
    FILM_ENTRY ||--o{ REVIEW_ASSIGNMENT : receives
    USERS ||--o{ REVIEW_ASSIGNMENT : reviews
    REVIEW_ASSIGNMENT ||--o| JURY_REVIEW : produces
    FILM_ENTRY ||--o| DECISION : receives
    USERS ||--o{ DECISION : records
    DECISION ||--o{ NOTIFICATION : generates
    USERS ||--o{ NOTIFICATION : receives
```

---

## Prerequisites

- Java 21 (e.g., Eclipse Temurin 21)
- MySQL 8.x/9.x (for local non-Docker execution)
- Docker & Docker Compose (optional, for containerized run and MySQL Testcontainers)
- Git

---

## Environment Variables

Copy `.env.example` to `.env` (never commit `.env`):

| Variable | Required | Default | Description |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | No | `dev` (local) / `prod` (Compose) | Spring profile (`application.yml` defaults to `dev` for direct local runs; `docker-compose.yml` and `.env.example` default to `prod`) |
| `SERVER_PORT` | No | `8080` | HTTP server port |
| `DB_NAME` | Compose | `film_festival_portal` | MySQL database name |
| `DB_URL` | Yes | `jdbc:mysql://localhost:3306/film_festival_portal?...` | JDBC URL |
| `DB_USERNAME` | Yes | `root` | Database user |
| `DB_PASSWORD` | Yes | *(empty)* | Database password |
| `MYSQL_ROOT_PASSWORD` | Compose | — | Root password for MySQL container |
| `JWT_SECRET` | **Yes** | *(empty — fails fast)* | Base64-encoded key, ≥ 32 decoded bytes (`openssl rand -base64 32`) |
| `JWT_EXPIRATION_MS` | No | `86400000` | JWT TTL in ms (24 hours) |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:3000,http://localhost:5173` | Comma-separated allowed origins |
| `BOOTSTRAP_ORGANIZER_EMAIL` | No | *(blank)* | Optional env-var organizer provisioning |
| `BOOTSTRAP_ORGANIZER_PASSWORD` | No | *(blank)* | Password for bootstrap organizer |
| `BOOTSTRAP_REVIEWER_EMAIL` | No | *(blank)* | Optional env-var reviewer provisioning |
| `BOOTSTRAP_REVIEWER_PASSWORD` | No | *(blank)* | Password for bootstrap reviewer |
| `APP_SEED_ENABLED` | No | `false` | Enables dev-only sample data (requires `dev` profile & empty DB) |
| `SEED_DEFAULT_PASSWORD` | If seeding | *(blank)* | Min 8 chars; used only when `APP_SEED_ENABLED=true` |
| `FILE_UPLOAD_DIR` | No | `./uploads/posters` | Local directory for uploaded poster images |

---

## Running Locally (MySQL)

1. Create the database:
   ```bash
   mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS film_festival_portal;"
   ```
2. Export Java 21 and required secrets (do not commit them):
   ```bash
   export JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home
   export DB_PASSWORD="<your_mysql_password>"
   export JWT_SECRET="$(openssl rand -base64 32)"
   ```
3. Optional — seed realistic demo data on an empty database (1 organizer, 2 filmmakers, 2 reviewers, 1 festival, 3 entries, 2 reviews, 2 decisions, 1 notification):
   ```bash
   export APP_SEED_ENABLED=true
   export SEED_DEFAULT_PASSWORD="<min-8-char-local-password>"
   ```
4. Start the application:
   ```bash
   ./mvnw spring-boot:run
   ```
5. Verify health: `GET http://localhost:8080/actuator/health`

---

## Running with Docker Compose

1. Create `.env` from `.env.example` and populate `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, and `JWT_SECRET` (`openssl rand -base64 32`).
   - `.env.example` and `docker-compose.yml` default to `SPRING_PROFILES_ACTIVE=prod` (safe `INFO` logging and minimal health details). Set `SPRING_PROFILES_ACTIVE=dev` in your local `.env` only when you explicitly want SQL debug logs or `APP_SEED_ENABLED=true`.
2. Start MySQL 8.4 + Spring Boot app:
   ```bash
   docker compose up --build -d
   docker compose ps
   ```
3. Check logs / stop:
   ```bash
   docker compose logs -f app
   docker compose down        # add -v only if you want to wipe volumes
   ```

The `Dockerfile` uses a multi-stage build (JDK 21 builder → JRE 21 Alpine runtime), runs as non-root `appuser`, exposes port `8080`, and includes a container health check.

---

## Running Tests

```bash
# Full build + H2 integration tests + MySQL Testcontainers (runs when Docker is available)
./mvnw clean verify

# Run only the real MySQL 8.4 Testcontainers suite (requires Docker running)
./mvnw test -Dtest=MySqlTestcontainersIntegrationTest
```

`MySqlTestcontainersIntegrationTest` uses `@Testcontainers(disabledWithoutDocker = true)` so it executes automatically in Docker-enabled environments and GitHub Actions CI, and skips cleanly when Docker is stopped locally.

---

## API Documentation & Postman

- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`
- Click **Authorize** in Swagger UI and paste a JWT returned by `/api/auth/login` or `/api/auth/register/filmmaker`.
- **Postman Collection:** Import both files from [`postman/`](postman/README.md):
  - `postman/FilmFestivalSubmissionPortal.postman_collection.json`
  - `postman/FilmFestivalSubmissionPortal.postman_environment.json`

### API Endpoint Overview

| Area | Endpoints | Access |
|---|---|---|
| Auth | `POST /api/auth/register/filmmaker`, `POST /api/auth/login`, `GET /api/auth/me` | Public (register/login), JWT (`/me`) |
| Profiles (Lab 02) | `POST/GET /api/profiles`, `GET /api/profiles/search?tag=`, `GET/PUT/PATCH /api/profiles/{id}` | Organizer; Filmmaker (own `{id}` only) |
| Listings & Submissions | `POST/GET /api/listings`, `GET /api/listings/search?tag=`, `GET /api/listings/by-owner/{ownerId}`, `GET/PUT/PATCH /api/listings/{id}`, `POST /api/listings/{id}/poster`, `POST /api/listings/{id}/submit`, `POST /api/listings/{id}/shortlist`, `GET /api/listings/submissions` | Organizer; Filmmaker (own entries, no shortlist/submissions) |
| Festivals | `POST/PUT /api/festivals`, `GET /api/festivals`, `GET /api/festivals/{id}`, `GET /api/festivals/{festivalId}/entries` | Organizer (writes & entries); Organizer/Filmmaker (reads) |
| Assignments | `POST/GET /api/assignments`, `GET /api/assignments/entry/{entryId}`, `GET /api/assignments/{id}`, `GET /api/assignments/reviewer/me` | Organizer; Reviewer (own only) |
| Jury Reviews | `POST /api/reviews`, `PUT /api/reviews/{id}`, `GET /api/reviews/{id}`, `GET /api/reviews/assignment/{assignmentId}`, `GET /api/reviews/entry/{entryId}` | Reviewer (assigned/own, unlocked only); Organizer (read-only) |
| Decisions | `POST /api/decisions`, `PUT /api/decisions/{id}`, `POST /api/decisions/{id}/publish`, `GET /api/decisions/{id}`, `GET /api/decisions/entry/{entryId}` | Organizer; Filmmaker (own `PUBLISHED` only) |
| Notifications | `GET /api/notifications/me`, `GET /api/notifications/me/unread`, `PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/me/read-all` | Filmmaker (own only) |

Paginated endpoints (`GET /api/listings/submissions`) use Spring Data `VIA_DTO` serialization (`content` + `page: { size, number, totalElements, totalPages }`).

### Demo Accounts (only when `APP_SEED_ENABLED=true` in `dev`)

- Organizer: `organizer@festival.local`
- Filmmakers: `ananya@filmmaker.local`, `rohan@filmmaker.local`
- Reviewers: `maya@jury.local`, `arjun@jury.local`
- Password for all seeded accounts: value of your local `SEED_DEFAULT_PASSWORD` env var.

---

## Security Rules & Hardening Checklist

- No hardcoded credentials or JWT secrets; missing/short `JWT_SECRET` fails startup immediately.
- Public registration always assigns `FILMMAKER` and ignores any injected `role` field.
- Disabled accounts presenting previously issued JWTs are rejected (`401`).
- Consistent JSON error responses without stack traces (`server.error.include-stacktrace: never`).
- Uploaded posters validate extension (`jpg`, `jpeg`, `png`, `webp`), MIME type, size (≤ 5 MB), use UUID filenames, and prevent path traversal.
- Seed data is gated behind `@Profile("dev")` and `app.seed.enabled=true` (default `false`).
- Docker container runs as non-root `appuser`; `.dockerignore` and `.gitignore` exclude `.env`, secrets, build artifacts, and uploaded files.

---

## Known Limitations

- **Poster serving:** Uploaded poster files are stored locally via `FileStorageService` (`LocalFileStorageService`, validated for extension/MIME/magic bytes and 5 MB max) and served by `WebConfig` at `/uploads/posters/**` using `PathResourceResolver` (path-traversal protection, 1-hour cache header). Requests require a valid JWT (no `permitAll()` bypass), though access is authentication-gated rather than per-entry ownership-gated (mitigated by UUID filenames). Cloud object storage (S3/GCS) is not configured.
- **Poster upload rollback edge case:** `FilmEntryService.uploadPoster` writes the image file before the database transaction commits. While `SELECT ... FOR UPDATE` prevents losing concurrent uploads from writing files, an unexpected database error during commit could leave an orphan file on disk.
- **Unlinked Lab 02 profiles:** Profiles created by an organizer without a linked `User` account cannot be self-linked via public registration (intentional protection against account takeover) and cannot have decisions published until linked.
- **Local Docker/MySQL verification:** See your local run instructions above — `MySqlTestcontainersIntegrationTest` requires a running Docker daemon.
