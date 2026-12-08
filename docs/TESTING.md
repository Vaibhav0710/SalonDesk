# Testing: SalonDesk

Status 2026-12-09: 90 backend tests green (26 unit: `SalonDeskPropertiesTest` 3, `PaiseTest` 6, `LoginRateLimiterTest` 4,
`TenantContextTest` 2, `CatalogServiceTest` 4, `ScheduleValidatorTest` 7; 64 integration: `HealthIT` 2, `SchemaIT` 9,
`GlobalExceptionHandlerIT` 6, `AuthIT` 14, `LoginFlowIT` 2, `AdminSalonIT` 8, `OwnerSalonIT` 8,
`OwnerCatalogIT` 7, `OwnerStaffIT` 8) and 9 frontend tests green (`format.test.ts` 3, `LoginPage.test.tsx` 2,
`ServicesPage.test.tsx` 2, `App.test.tsx` 2).
Docker Desktop must be running for `*IT` tests; the first run pulls `postgres:16-alpine` (about 2 min).

## Stack

| Layer | Tools |
|---|---|
| Backend unit | JUnit 5, AssertJ, Mockito |
| Backend integration | Spring Boot Test, MockMvc, Testcontainers PostgreSQL (real Postgres, so the exclusion constraint is tested for real) |
| Frontend | Vitest, React Testing Library, MSW to fake the API |
| End-to-end (from week 3) | Playwright: one happy path for online booking and one for the owner day |

## How to run

- All backend: `cd backend && mvn verify` (Docker must be running).
- One test: `mvn -Dtest=AvailabilityServiceTest test`; one IT: `mvn -Dit.test=BookingFlowIT verify`.
- Frontend: `cd frontend && npm test`; one file `npx vitest run src/pages/public/BookingFlow.test.tsx`.
- Coverage: JaCoCo reports in `backend/target/site/jacoco/` (unit) and `backend/target/site/jacoco-it/`
  (integration); aim for 80%+ on new code, 95%+ on `availability` and
  `booking`.

## Layout

- `backend/src/test/java/...` mirrors main packages. `*Test` = unit, `*IT` = integration.
- Shared test helpers in `platform/testsupport` (test data builders, a fixed `Clock`, a logged-in-user helper).

## Test data and environment

- Each IT class gets a clean schema (Flyway migrate on a shared container, tables truncated between tests).
- Times are fixed with an injected `Clock` (e.g. Tue 2026-12-15 09:00 Asia/Kolkata). Never depend on the real date.
- Invented names and numbers only (`9000000001`…).

## What must always be tested

1. **Availability:** working-hour blocks and breaks, time off, existing bookings, slot step, minimum notice,
   booking window, services longer than the remaining block, end of day, multi-service duration, "any stylist".
2. **No double booking:** two concurrent create calls for the same stylist and time → exactly one succeeds, the other
   gets 409 (real Postgres, parallel threads).
3. **Back-to-back is allowed:** 10:00–11:00 and 11:00–12:00 both succeed.
4. **Price from DB:** request with any extra price field is ignored; total equals sum of DB prices.
5. **Tenant isolation:** for every owner endpoint, a user of salon B gets 404 on salon A's data.
6. **Status transitions:** every allowed and a sample of forbidden changes.
7. **Expiry:** pending bookings past `expires_at` become `EXPIRED` and free the slot.
8. **Reports:** only `COMPLETED` bookings count as revenue.
9. **Security:** unauthenticated → 401 on owner/admin paths; wrong role → 403; CSRF missing → 403.
10. **Time zones:** a booking at 23:30 IST lands on the right day in the calendar and reports.

## Faking external things

- No external APIs in v1. WhatsApp is only a generated URL, tested as a string.
- Frontend tests fake the backend with MSW handlers.

## Rules

- One test style: integration tests extend `PostgresIT` and call the API through `mockMvc`, with `.with(csrf())`
  on POST/PUT/PATCH/DELETE.
- One exception: `LoginFlowIT` uses real HTTP on a random port, because MockMvc's `csrf()` helper skips the real
  CSRF check and MockMvc does not apply the session cookie settings. Keep anything about the CSRF flow or cookie
  flags there.
- Start each integration test with `resetDatabase()` (empty tables + the platform admin) and log in through
  `testUsers()`: `loginAsAdmin()`, `loginAsNewOwner("slug")` or `login(email, password)`. Each returns the
  `SESSION` cookie to pass with `.cookie(...)`.
- A time-based rule is tested with `MutableClock` (in `platform/testsupport`), never with sleeps.
- Keep tests plain and readable: no clever helpers when a few clear lines will do.

- Tests never touch the dev or production database.
- A bug fix starts with a failing test that reproduces it.
- Flaky tests are fixed or removed the same day, never retried blindly.

## Manual checks before showing a salon

- Book from a real Android phone on mobile data through the public link.
- Owner flow on the phone: add walk-in, complete, no-show, send WhatsApp reminder (opens WhatsApp with text).
- Two phones booking the same slot at once: one gets "just taken".
