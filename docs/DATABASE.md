# Database: SalonDesk

Date: 2026-12-08 · Status: V1 (core schema) and V2 (sessions) written and applied locally

## Engine and connection

- PostgreSQL 16+ (local dev: Postgres 18 on this laptop; tests: `postgres:16-alpine` container).
- Local dev layout (same pattern as the other projects): database `salondesk` owned by Vaibhav; a separate setup
  login (not the app login)
  creates schema `salondesk` and the app login `salondesk_app` (USAGE, CREATE on that schema only,
  `search_path salondesk`); `btree_gist` is created by that setup login in schema `salondesk` before the first migration.
  Set up 2026-12-08; migrations V1 and V2 applied.
- Hosted (from week 4): Neon or Supabase Postgres. Both support the `btree_gist` extension we need.
- Connection comes only from env vars: `SALONDESK_DB_URL`, `SALONDESK_DB_USER`, `SALONDESK_DB_PASSWORD`.
- Tests use a separate local database, `salondesk_test` (schema `salondesk`, owned by `salondesk_app`), set by
  `SALONDESK_TEST_DB_URL`. Tests empty every table, so `PostgresIT` refuses to run unless the database name ends in
  `_test`; the dev database is never touched.

## Conventions

- Primary keys: `uuid` default `gen_random_uuid()`.
- Times: `timestamptz` (stored UTC). Weekly hours: `time` + `smallint` day (1 = Monday … 7 = Sunday, ISO).
- Money: `bigint` paise, `CHECK (x >= 0)`.
- Enums: `text` + `CHECK` constraint (readable, easy to extend through a migration).
- Every salon-owned table has `salon_id uuid NOT NULL REFERENCES salon(id)`.
- `created_at`, `updated_at` on every table; `version bigint` (optimistic locking) on `booking`.

## Tables

| Table | Purpose | Key columns |
|---|---|---|
| `app_user` | Login accounts (admin, owners, staff) | `email` unique (lower-cased), `password_hash`, `full_name`, `must_change_password`, `platform_admin` bool, `enabled` |
| `salon` | A salon (tenant) | `slug` unique, `name`, `phone`, `address`, `timezone` default `Asia/Kolkata`, `slot_step_min` (15), `booking_window_days` (30), `min_notice_min` (60), `auto_confirm` (true), `pending_expiry_min` (120), `status` (`ACTIVE`/`SUSPENDED`) |
| `salon_member` | Which user belongs to which salon and how | `salon_id`, `user_id`, `role` (`OWNER`/`STAFF`), `staff_id` (null for owners); unique `(user_id)` in v1 (one salon per account) |
| `staff` | A stylist | `salon_id`, `name`, `phone`, `active`, `display_order` |
| `service` | A service on the menu | `salon_id`, `name`, `category`, `price_paise`, `duration_min` (`CHECK > 0 AND <= 480`), `active` |
| `staff_service` | Who can do what | `staff_id`, `service_id` (PK both) |
| `working_hours` | Weekly blocks per stylist; gaps are breaks | `staff_id`, `day_of_week`, `start_time`, `end_time` (`CHECK start_time < end_time`) |
| `staff_time_off` | Leave or blocked time | `staff_id`, `starts_at`, `ends_at`, `reason` |
| `customer` | A salon's customer | `salon_id`, `phone` (10 digits, `CHECK`), `name`, `blocked`; unique `(salon_id, phone)` |
| `booking` | An appointment | `salon_id`, `staff_id`, `customer_id`, `starts_at`, `ends_at`, `status`, `source` (`ONLINE`/`WALK_IN`/`PHONE`), `total_paise`, `expires_at` (pending only), `manage_token_hash`, `notes`, `version` |
| `booking_item` | Services inside a booking, **copied** at booking time | `booking_id`, `service_id`, `service_name`, `price_paise`, `duration_min`, `position` |
| `spring_session`, `spring_session_attributes` | Login sessions | Created by Spring Session JDBC's schema script via a Flyway migration |

`booking.status`: `PENDING`, `CONFIRMED`, `COMPLETED`, `NO_SHOW`, `CANCELLED`, `EXPIRED`.
Active (holds the slot): `PENDING`, `CONFIRMED`.

## The clash rule (most important constraint)

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE booking ADD CONSTRAINT booking_no_overlap
  EXCLUDE USING gist (
    staff_id WITH =,
    tstzrange(starts_at, ends_at, '[)') WITH &&
  ) WHERE (status IN ('PENDING', 'CONFIRMED'));

ALTER TABLE booking ADD CONSTRAINT booking_time_order CHECK (starts_at < ends_at);
```

`[)` means a booking ending at 11:00 does not clash with one starting at 11:00. The app maps a violation of
`booking_no_overlap` to HTTP 409.

## Relations

`salon` 1–n `staff`, `service`, `customer`, `booking`, `salon_member` · `staff` n–n `service` via `staff_service` ·
`staff` 1–n `working_hours`, `staff_time_off`, `booking` · `booking` 1–n `booking_item`. Composite foreign keys `booking_staff_same_salon` and
`booking_customer_same_salon` make the database reject a booking whose stylist or customer belongs to another salon · `app_user` 1–1
`salon_member` (v1).

## Indexes worth knowing

- `booking (salon_id, starts_at)` for the day calendar and reports.
- `booking (staff_id, starts_at)` for availability (the gist index from the constraint also helps).
- `booking (status, expires_at) WHERE status = 'PENDING'` for the expiry job.
- `customer (salon_id, phone)` unique.

## Migrations

- Flyway, files in `backend/src/main/resources/db/migration/`, named `V<n>__<what>.sql` (e.g. `V1__core_schema.sql`).
- To add one: create the next number; never edit a migration that has run anywhere.
- Flyway runs at app start in every environment.

## Seed data

- Dev/demo: a `demo` Spring profile seeds one salon ("Demo Studio"), 3 stylists, 10 services, hours and a few
  bookings, for the salon pitch. Invented names only; never real customer data.
- The platform admin account is created at first start from `SALONDESK_ADMIN_EMAIL` /
  `SALONDESK_ADMIN_INITIAL_PASSWORD` if it does not exist, with `must_change_password = true`.

## Backup and restore

- Hosted: use the provider's daily backups plus a weekly `pg_dump` kept off the provider.
- Before the first real salon: run one restore into a scratch database and check booking counts match.
