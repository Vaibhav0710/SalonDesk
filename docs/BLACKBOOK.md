# Blackbook: SalonDesk

## Part 1: Project report

**Title:** SalonDesk: a booking and day-calendar system for small salons

**Abstract.** Small salons in India manage appointments through phone calls, WhatsApp and paper registers, which
leads to double bookings, no-shows and no view of daily revenue. SalonDesk gives each salon a public booking link,
books per stylist with clash prevention enforced in the database, and gives the owner a phone-friendly day calendar
with one-tap WhatsApp reminders and simple revenue reports. It is built as a modular Spring Boot monolith with
PostgreSQL and a React web app, designed to run for under ₹1,000 a month.

**Problem statement.** See `PRD.md` → Problem.

**Objectives.**
1. Zero double bookings, including concurrent online bookings.
2. A full salon day manageable from a phone.
3. Strict separation of each salon's data.
4. Low running cost so small salons can afford it.

**Scope.** v1 as listed in `PRD.md` (booking, staff schedules, owner calendar, WhatsApp links, reports). Payments,
automatic messaging and other languages are future scope.

**Methodology.** Review of an existing open tutorial implementation (found unsuitable, see log) → requirements from
salon needs → modular-monolith design → test-first implementation in weekly increments → demo to real salons in
week 2 → pilot with 3 salons.

**System design.** See `ARCHITECTURE.md` and `DATABASE.md`.

**Modules.** platform, salon, staff, catalog, customer, availability, booking, notify, report.

**Implementation highlights.** Not built yet. Planned: Postgres exclusion constraint for clash prevention,
availability engine with injected clock, session-based auth with tenant context.

**Results.** None yet (to add: test counts, coverage, screenshots, pilot salon feedback).

**Challenges.** To be recorded during the build.

**Future scope.** Automatic WhatsApp reminders (Meta Cloud API), online deposits (Razorpay), Hindi/Marathi UI,
email password reset, chains/branches, reuse of `platform/` as a template for a broker ledger app.

**References.** Spring Boot, Spring Security, Spring Session and Flyway documentation; PostgreSQL docs on exclusion
constraints and range types; India Digital Personal Data Protection Act 2023.

## Part 2: Log (newest first)

### 2026-12-08: Task 5 done: salon setup by the platform admin (FR1)
- `POST /api/admin/salons` creates the salon, the owner's login (temporary password shown once) and the
  `salon_member` link in one transaction. Duplicate link → 409 `SLUG_TAKEN`, used email → 409 `EMAIL_TAKEN`,
  unknown timezone → 400 `INVALID_TIMEZONE`; checks run before anything is saved.
- `TenantContext` gives every later owner/staff endpoint the salon id from the session.
- Decision: account creation lives in the shared `AccountService`, so salon setup and staff logins use one path.
- Known limit: two admins creating the same link at the same instant would get a 500 from the unique constraint
  instead of a 409. Only one admin exists, so this is accepted for now.
- Verified: 56 tests green; the app starts on local Postgres 18 with the new entity mappings and refuses the
  endpoint without login (401) and for an admin who has not changed the first password (403).

### 2026-12-08: Task 4 done: login, sessions, CSRF, admin bootstrap
- Session login (`/api/auth/login`, `/me`, `/password`, `/logout`, `/csrf`) with sessions stored in Postgres
  (Spring Session JDBC). Session cookie `Secure; HttpOnly; SameSite=Lax`, 12 h idle timeout, new session id at login
  and after a password change.
- Default deny: only `/api/public/**`, login, csrf and health are open; `/api/admin|owner|staff/**` need the role.
- The first platform admin is created from the env settings and must change the password before doing anything else.
- **Incident (caught before commit):** with `csrf.spa()` the web app's login would have been refused, because
  `/api/auth/csrf` returned a masked token while `spa()` expects the raw cookie value in the header. All MockMvc
  tests passed because `.with(csrf())` skips the real check. Found by logging in to the running app with curl.
  Fix: plain cookie repository (HttpOnly) + plain request handler. Lesson: test the CSRF flow over real HTTP
  (`LoginFlowIT`).
- **Bug (caught by tests):** Spring Session stores the principal's name in a 100-character column; the session user
  had no name, so its full `toString()` (with the email) was used and did not fit. `CurrentUser` now returns the
  user id as its name.
- Decision: login rate limit as a small in-memory class rather than Bucket4j: same rule, one fewer library.
  Per-IP limit postponed until the reverse proxy passes real client IPs.
- Verified: 46 tests green; real app on local Postgres 18: CSRF token → login 200 with the right cookie flags,
  admin path blocked with `PASSWORD_CHANGE_REQUIRED`, session row stores only the user id, no generated default
  password in the log.

### 2026-12-08: Task 3 done: money type, error responses, clock
- `Paise` record: money is whole paise, never negative; `ofRupees("1.234")` is refused instead of rounded.
- One `GlobalExceptionHandler`: every error is `{ "code", "message" }`. Only messages written for users are sent;
  anything unexpected is logged and answered with "Something went wrong." (tested: an exception text containing
  "password" never reaches the response).
- Decision: Spring's own errors (unknown path, wrong method) keep their real status code instead of becoming 500,
  so a missing page is still a 404.
- One `Clock` bean (UTC) is the only source of "now", so later booking rules can be tested at a fixed time.
- `.gitattributes` added so files keep LF line endings and the CRLF warnings stop.
- Verified: 26 tests green (`PaiseTest` 6, `GlobalExceptionHandlerIT` 6, earlier 14).

### 2026-12-08: Task 2 done: database schema
- `V1__core_schema.sql`: all 11 tables from DATABASE.md, CHECK rules for phone, slug, price, duration and
  statuses, and the `booking_no_overlap` exclusion constraint (`btree_gist`).
- Decision: composite foreign keys (`staff (id, salon_id)`, `customer (id, salon_id)`) so the database itself
  refuses a booking that mixes salons. Small cost, strong guarantee for tenant isolation.
- `V2__spring_session.sql` copied unchanged from the spring-session-jdbc 4.2.0 jar, so it matches the library.
- Verified: 9 `SchemaIT` tests on Postgres 16 (overlap rejected, back-to-back allowed, cancelled/expired free the
  slot, cross-salon stylist rejected); both migrations applied to the local Postgres 18 database and the app
  started healthy. Local DB: schema `salondesk`, login `salondesk_app`, secrets only in `backend/.env`.

### 2026-12-08: Simplified Task 1 code (Vaibhav's rule: standard, simple, easy to understand)
- JaCoCo: one execution with the four standard goals instead of a custom merge setup (two reports now:
  `jacoco/` unit, `jacoco-it/` integration).
- `HealthIT` uses MockMvc like every later test will; `PostgresIT` now provides `mockMvc`.
- Clearer comment on the `.env` import line in `application.yml`. Still 5 tests green.

### 2026-12-08: Task 1 done: backend skeleton
- Spring Boot **4.2.0** instead of the planned 3.x: 4.2.0 is the current release and 3.x free support has ended.
  Boot 4 changes met: starters are per module (`spring-boot-starter-webmvc`, `spring-boot-starter-flyway`);
  Testcontainers 2 renamed artifacts (`testcontainers-postgresql`) and packages (`org.testcontainers.postgresql`).
- Settings are a validated `SalonDeskProperties` record; a missing value stops startup with a clear message
  (checked for real: `salondesk.adminEmail: must not be blank`). Flyway opens the DB before that check runs, so a
  missing DB fails first; acceptable, both are required.
- Actuator shows `health` only (`/actuator/env` → 404, checked against the running jar).
- Results: 3 unit + 2 integration tests green. The app booted against a throwaway Postgres container because the
  local `salondesk` database is not created yet.

### 2026-12-08: Project started, docs and week-1 plan written
- Name **SalonDesk**, English-only v1. Design approved by Vaibhav.
- Pricing idea to test: first 3 salons free for 2 months, then ₹399/month or ₹3,999/year with setup included.
  This is a guess to validate with salons, not research.
- Plan: build v1 in about 4–5 weeks at ~20 h/week, show a working demo to 2 salons in week 2.

### 2026-12-08: Decision: Spring Boot monolith, not Supabase-only or Python
- Goal is both income and a Java portfolio project. Business rules live in tested Java.
- Rejected Supabase-only (fast, but no Java value and free projects pause when idle) and Python/FastAPI (no gain
  over either).
- Frontend on Cloudflare Pages, because Vercel's free Hobby plan does not allow commercial use.

### 2026-12-08: Decision: boilerplate later, not first
- A broker ledger app (manufacturers, shops, cloth products, paid vs due) is planned next. It shares only the
  plumbing (~25–30%): auth, tenancy, money, errors, setup.
- Decision: keep that plumbing in a clean `platform/` package here and extract it into a template when the broker
  app starts. Building a template first would guess at needs and add another unfinished project.

### 2026-12-08: Decision: rebuild instead of fixing the downloaded tutorial
- Reviewed `../Saloon/` (10 Spring Boot microservices + React). Found: client can set its own payment amount;
  anyone can sign up as ADMIN; booking status changeable by anyone; open WebSocket leaking booking events; single
  customer per salon at a time; pending and cancelled bookings block slots forever; tutorial author's keys
  hard-coded; images hotlinked from other companies; no licence; needs Keycloak + RabbitMQ + 9 databases to host.
- Lesson: check licence, security and hosting cost of borrowed code before planning to sell it.
