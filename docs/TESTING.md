# Testing: SalonDesk

Status 2026-12-10 (week 2 reviewed): 133 backend tests green on local Postgres: 34 unit (`SalonDeskPropertiesTest` 3,
`PaiseTest` 6, `LoginRateLimiterTest` 4, `TenantContextTest` 2, `CatalogServiceTest` 4, `ScheduleValidatorTest` 7,
`SlotCalculatorTest` 6, `ManageTokensTest` 2) and 99 integration in 15 `*IT` classes (week 1's 9 plus `PublicSalonIT` 5,
`AvailabilityIT` 9, `OnlineBookingIT` 13, `ConcurrentBookingIT` 1, `ManageBookingIT` 6, `PendingExpiryIT` 1).
22 frontend tests green (`format.test.ts` 5, `shifts.test.ts` 4, `LoginPage.test.tsx` 2, `ServicesPage.test.tsx` 2,
`App.test.tsx` 2, `BookingFlowPage.test.tsx` 2, `ManageBookingPage.test.tsx` 2, `StaffEditPage.test.tsx` 3).
Integration line coverage: availability 95.8%, booking 83.9%, customer 86.4%, salon 99.3%, staff 90.5%.

## Stack

| Layer | Tools |
|---|---|
| Backend unit | JUnit 5, AssertJ, Mockito |
| Backend integration | Spring Boot Test, MockMvc, local PostgreSQL test database `salondesk_test` (real Postgres, so the exclusion constraint is tested for real) |
| Frontend | Vitest, React Testing Library, MSW to fake the API |
| End-to-end (from week 3) | Playwright: one happy path for online booking and one for the owner day |

## How to run

- All backend: `cd backend && mvn verify` (local Postgres running; `SALONDESK_TEST_DB_URL` set in `backend/.env`).
- One test: `mvn -Dtest=AvailabilityServiceTest test`; one IT: `mvn -Dit.test=BookingFlowIT verify`.
- Frontend: `cd frontend && npm test`; one file `npx vitest run src/pages/public/BookingFlow.test.tsx`.
- Coverage: JaCoCo reports in `backend/target/site/jacoco/` (unit) and `backend/target/site/jacoco-it/`
  (integration); aim for 80%+ on new code, 95%+ on `availability` and
  `booking`.

## Layout

- `backend/src/test/java/...` mirrors main packages. `*Test` = unit, `*IT` = integration.
- Shared test helpers in `platform/testsupport` (test data builders, a fixed `Clock`, a logged-in-user helper).

## Test data and environment

- All IT classes share the local `salondesk_test` database: Flyway migrates it once, and `resetDatabase()` truncates
  every table before each test. `PostgresIT` refuses to truncate unless the database name ends in `_test`.
- The same-moment booking test (`ConcurrentBookingIT`) runs 5 races per run; when booking code changes, run it a few
  times (`mvn verify -Dit.test=ConcurrentBookingIT`).
- Test clock: `TestClockConfig` registers a `@Primary` `MutableClock`, and `PostgresIT.resetDatabase()` resets it to
  Monday `2026-12-14T03:30:00Z` (09:00 IST). Tests advance or set `clock` rather than using the real date.
- Background jobs: `PostgresIT` sets `salondesk.jobs.enabled=false` so `PendingExpiryJob` never runs unexpectedly
  during tests; tests call `BookingService.expireOverdue(clock.instant())` directly.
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
