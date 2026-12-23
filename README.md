# SupportDesk – Help Desk Ticket Management System

Java 17 · Spring Boot · Spring MVC + **Thymeleaf** UI · REST API (JWT) · Spring Security · Spring Data JPA · MySQL · Flyway

Customers raise tickets, admins assign them to agents (manually or with *least-busy-agent* auto-assignment),
agents work them through a controlled workflow, and everything is audited, notified and reported.

## Quick start

### 1. Start MySQL
```bash
docker compose up -d db            # MySQL 8.4 on localhost:3306, database "support_desk", root/root
```
(or use any local MySQL 8 and set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`).

### 2. Run the application
```bash
./mvnw spring-boot:run             # Windows: mvnw.cmd spring-boot:run
```
Open **http://localhost:8080** – the schema is created by Flyway and demo data is seeded on first start.

### Everything in Docker
```bash
docker compose up -d --build       # MySQL + app on http://localhost:8080
```

## Demo accounts (seeded)

| Role     | Email                         | Password      |
|----------|-------------------------------|---------------|
| Admin    | admin@supportdesk.com         | admin@1205    |
| Agent    | rohan.agent@supportdesk.com   | agent@1205    |
| Agent    | priya.agent@supportdesk.com   | agent@1205    |
| Customer | aniketyelameli@gmail.com      | aniket@1205   |
| Customer | sandeshyelameli@gmail.com     | sandesh@1205  |

You can also self-register as a customer at `/register`. **Change or remove the seed accounts before any real deployment** (`config/DataInitializer.java`).

## Configuration (environment variables)

| Variable          | Default                                   | Purpose |
|-------------------|-------------------------------------------|---------|
| `DB_URL`          | `jdbc:mysql://localhost:3306/support_desk?createDatabaseIfNotExist=true…` | JDBC URL |
| `DB_USERNAME`     | `root`                                    | DB user |
| `DB_PASSWORD`     | `root`                                    | DB password |
| `JWT_SECRET`      | built-in **dev-only** key                 | Base64 HMAC key (≥ 32 bytes) for the REST API. Generate: `openssl rand -base64 48` |
| `DDL_AUTO`        | `none`                                    | Set to `validate` to make Hibernate verify the schema at startup |
| `UPLOAD_DIR`      | `uploads`                                 | Where attachments are stored |
| `PORT`            | `8080`                                    | HTTP port |
| `THYMELEAF_CACHE` | `false`                                   | Template caching (set `true` in production) |

## Roles and permissions

| Feature                         | Customer        | Agent                          | Admin |
|---------------------------------|-----------------|--------------------------------|-------|
| Create ticket                   | ✔               | ✔                              | ✔     |
| View tickets                    | own             | assigned / own / unassigned queue | all |
| Assign / reassign / auto-assign | –               | –                              | ✔     |
| Accept a ticket                 | –               | ✔ (assigned to me, or from queue) | –  |
| Change status                   | close own resolved | assigned tickets            | all   |
| Change priority                 | –               | assigned tickets               | all   |
| Reopen a resolved ticket        | own             | –                              | ✔     |
| Comments / attachments          | ✔               | ✔ (+ internal notes)           | ✔ (+ internal notes) |
| Rate resolved ticket            | own             | –                              | –     |
| Manage agents, users, categories, reports | –     | –                              | ✔     |

Permissions are enforced in the backend (Spring Security URL rules, `@PreAuthorize`, and object-level checks in the services), not by hiding buttons.

## Ticket workflow

```
OPEN ──assign──▶ ASSIGNED ──accept/start──▶ IN_PROGRESS ──resolve──▶ RESOLVED ──confirm──▶ CLOSED
  └─ agent takes it from the queue ─────────▶ IN_PROGRESS              └─ reopen ─▶ REOPENED ─▶ IN_PROGRESS
```
All rules live in `TicketWorkflowService`. SLA targets used for the *overdue* flag: Critical 4 h · High 24 h · Medium 72 h · Low 120 h (`util/SlaPolicy`).

## Web UI pages

| Page | URL | Who |
|------|-----|-----|
| Login / Register | `/login`, `/register` | public |
| Customer dashboard, my tickets, new ticket | `/customer/dashboard`, `/customer/tickets`, `/customer/tickets/new` | all roles |
| Ticket details (comments, files, actions, history) | `/tickets/{id}` | with access |
| Agent dashboard, assigned tickets, unassigned queue | `/agent/dashboard`, `/agent/tickets`, `/agent/tickets/queue` | agent |
| Admin dashboard, all tickets, agents, users, categories, reports | `/admin/dashboard`, `/admin/tickets`, `/admin/agents`, `/admin/users`, `/admin/categories`, `/admin/reports` | admin |
| Notifications | `/notifications` | all roles |

The browser UI uses **session login with CSRF protection**; the REST API under `/api/**` uses **stateless JWT bearer tokens**. Both call the same services.

## REST API (JWT)

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@supportdesk.com","password":"admin@1205"}' | jq -r .accessToken)

curl -H "Authorization: Bearer $TOKEN" 'localhost:8080/api/tickets?page=0&size=10&status=OPEN&priority=HIGH&q=wifi'
```

| Area | Endpoints |
|------|-----------|
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me` |
| Tickets | `POST /api/tickets`, `GET /api/tickets`, `GET /api/tickets/{my,assigned,unassigned}`, `GET/PUT /api/tickets/{id}`, `PATCH /api/tickets/{id}/{status,priority}`, `POST /api/tickets/{id}/{reopen,accept,rating}`, `GET /api/tickets/{id}/history` |
| Comments | `POST/GET /api/tickets/{id}/comments` |
| Attachments | `POST/GET /api/tickets/{id}/attachments`, `GET /api/attachments/{id}/download` |
| Notifications | `GET /api/notifications`, `GET /api/notifications/unread-count`, `PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/read-all` |
| Categories | `GET /api/categories` |
| Agent | `GET /api/agent/performance` |
| Admin | `GET /api/admin/tickets`, `POST /api/admin/tickets/{id}/{assign,auto-assign}`, `PATCH /api/admin/tickets/{id}/reassign`, `GET/POST /api/admin/agents`, `GET /api/admin/agents/workload`, `GET /api/admin/users`, `PATCH /api/admin/users/{id}/toggle-active`, `GET /api/admin/dashboard`, `GET/POST/PUT /api/admin/categories`, `PATCH /api/admin/categories/{id}/toggle` |

List endpoints accept `page`, `size`, `status`, `priority`, `categoryId`, `q`, `overdue`, `sortBy` (`createdAt|updatedAt|status|priority`) and `dir` (`asc|desc`).

## Project layout

```
src/main/java/com/aniket/supportdesk/
├── config/      SecurityConfig (JWT chain + session chain), PasswordConfig, DataInitializer
├── security/    JwtService, JwtAuthenticationFilter, CustomUserDetailsService
├── controller/  REST controllers (/api/**)
├── web/         Thymeleaf controllers, model advice, HTML error handling
├── service/     business logic (tickets, workflow, assignment, comments, attachments, audit, notifications, dashboard…)
├── repository/  Spring Data JPA repositories
├── entity/      JPA entities        enums/  dto/  exception/  util/
src/main/resources/
├── db/migration/V1__init_schema.sql    Flyway schema
├── templates/                          Thymeleaf pages (auth, customer, agent, admin, tickets, fragments)
└── static/css/app.css
```

## Tests
```bash
./mvnw test
```
Unit tests cover the workflow rules, SLA policy and search-criteria encoding. The UI loads Bootstrap from a CDN, so the browser needs internet access.

## Not included yet
E-mail notifications (notifications are stored in the database and shown in the app), rate limiting on login, and content-sniffing of uploaded files.
