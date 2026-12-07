# Architecture: SalonDesk

Date: 2026-12-08 · Status: designed, not built

## Overview

```
 Customer phone ──► Public pages (/s/<slug>) ─┐
                                              ├─► React + Vite SPA ──HTTPS JSON──► Spring Boot app ──► Postgres
 Owner / staff ───► Owner app (/app/...) ─────┘   (Cloudflare Pages)               (one deployable)     (Neon or
                                                                                    + scheduler         Supabase)
 Owner taps "Send reminder" ──► wa.me link ──► WhatsApp on the owner's phone (no server call to WhatsApp)
```

One backend process, one database. No microservices, no message broker, no Keycloak: a small salon product does not
need them, and every extra moving part costs money and time.

## Modules (backend package `dev.vaibhavjain.salondesk`)

| Module | Owns |
|---|---|
| `platform` | Login, sessions, password hashing, `TenantContext` (current salon), roles, error responses, money (`Paise`), clock, audit fields, rate limiting. Knows nothing about salons; will become the reusable template |
| `salon` | Salon profile and settings, slug, platform-admin salon setup |
| `staff` | Stylists, staff-to-service links, weekly working hours, time off, staff logins |
| `catalog` | Services (name, category label, price, duration, active) |
| `customer` | Customers per salon (name, phone), blocked flag |
| `availability` | Computes free start times per stylist and day: working hours − time off − active bookings, stepped by the slot size, respecting minimum notice and booking window. Pure logic + one query |
| `booking` | Create (online / walk-in / phone), confirm, cancel, complete, no-show, reschedule, expiry job, manage-link tokens |
| `notify` | Builds WhatsApp `wa.me` links and message text for confirmations and reminders |
| `report` | Revenue and counts by day, month, stylist, service (completed bookings only) |

Rule: modules talk through their service classes, never through another module's repository.

## Main data flows

**Online booking**
1. SPA calls `GET /api/public/salons/{slug}/availability?services=..&staff=..&date=..`.
2. `availability` loads working hours, time off and active bookings for that day and returns free start times.
3. Customer submits `POST /api/public/salons/{slug}/bookings` with service ids, staff id (or none = any), start
   time, name, phone.
4. `booking` (one transaction): rate-limit check → reload services from DB (price, duration) → check staff does all
   services → check slot is inside working hours and notice/window rules → upsert customer → insert booking.
5. Postgres exclusion constraint rejects an overlap that slipped past step 4 (two requests at the same moment);
   the app maps it to `409 Slot just taken`.
6. Response gives the booking summary and a one-time manage token (only its hash is stored).

**Expiry:** a `@Scheduled` job each minute sets `PENDING` bookings past `expires_at` to `EXPIRED`. Booking creation
also expires stale pending rows for that stylist inside its own transaction, so a late job never blocks a slot.

**Owner actions:** `/api/owner/**` endpoints read the salon id from the session (`TenantContext`), load the booking
with `WHERE id = ? AND salon_id = ?`, check the allowed status change, save.

## Tech stack

| Part | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.2.0 (Spring Framework 7; latest GA on 2026-12-08), Spring Web MVC, Spring Security, Spring Session JDBC, Spring Data JPA, Bean Validation, Flyway, Bucket4j (rate limits). Security, sessions and Bucket4j are added in Task 4, when first needed |
| Database | PostgreSQL 16+ (local dev: Postgres 18; hosted: Neon or Supabase Postgres) with `btree_gist` |
| Frontend | React 18 + Vite + TypeScript, React Router, TanStack Query, plain CSS with design tokens |
| Tests | JUnit 5, AssertJ, Mockito, Spring Boot Test, Testcontainers 2 (`postgres:16-alpine`), JaCoCo 0.8.16; Vitest + Testing Library |
| Hosting | SPA on Cloudflare Pages (free tier allows commercial use); backend on an Oracle free VM or a small paid host; managed Postgres |

## Folder structure (planned)

```
SalonDesk/
├── backend/
│   ├── pom.xml
│   └── src/main/java/dev/vaibhavjain/salondesk/{platform,salon,staff,catalog,customer,availability,booking,notify,report}
│       src/main/resources/{application.yml, db/migration/V1__....sql}
│       src/test/java/... (mirrors main)
├── frontend/
│   └── src/{pages/public, pages/owner, components, api, styles}
└── docs/
```

## Key decisions

| Decision | Why | Rejected |
|---|---|---|
| Rebuild instead of fixing the tutorial | Tutorial has no licence, critical payment/auth flaws, needs 10 services + Keycloak + RabbitMQ to host | Fixing in place |
| One Spring Boot app (modular monolith) | Cheap to host, simple to test and deploy, still shows clean module design | Microservices |
| Spring Boot over Supabase-only | Product + Java portfolio piece; business rules in tested Java | Supabase + RLS only (faster but no Java value, free tier pauses) |
| Session cookie (Spring Session JDBC) + CSRF token | Sessions can be revoked; no token in localStorage. SPA and API on the same site (`app.` / `api.` subdomains) so `SameSite=Lax` works | JWT in localStorage; Keycloak |
| Exclusion constraint for clashes | Correct under concurrency without app locks | Check-then-insert only |
| `wa.me` links for messages | Free, no Meta approval, owner sends from own WhatsApp | WhatsApp Cloud API (v2), SMS (needs DLT registration) |
| Spring Boot 4 instead of 3 | Boot 3.x free support has ended; a new project should start on the current major | Boot 3.5 |
| UUID primary keys | Ids are not guessable or countable | Sequential ids |
| Cloudflare Pages for the SPA | Free tier allows commercial use | Vercel Hobby (non-commercial only) |

## Known limits (v1)

- One salon per owner account; no chains or branches.
- Booking is per stylist; no separate chair or room resources.
- Multi-service bookings run back-to-back with one stylist.
- No email sending: password reset is done by the platform admin.
- Reminders need the owner to tap a button; nothing is sent automatically.
