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
1. SPA calls `GET /api/public/salons/{slug}` (`PublicSalonService`: active services and active stylists with active
   service ids only) and `GET /api/public/salons/{slug}/availability?services=..&staff=..&date=..`.
2. `AvailabilityService` loads salon config, services, qualified active stylists, weekly hours, time off and active
   bookings (`CONFIRMED`, or `PENDING` with `expires_at > now`) in constant O(1) batch queries, then runs
   `SlotCalculator` aligned to the slot step from local midnight. "Any available" orders free stylists per slot by
   fewest active bookings that day, then `display_order`, then name.
3. Customer submits `POST /api/public/salons/{slug}/bookings` with service ids, staff id (or none = any), date, time,
   name, phone.
4. `BookingService.createOnline` (one transaction): resolves active salon and services from DB (price and duration
   never taken from request) → checks blocked phone (`403 PHONE_BLOCKED`) and 2-active-upcoming-booking limit
   (`409 TOO_MANY_BOOKINGS`) → checks `AvailabilityService` for that exact slot and picks the stylist (never swapping a
   chosen one) → locks that stylist's row (`StaffService.lockForBooking`, `SELECT ... FOR UPDATE`) and checks the
   slot again (`409 SLOT_TAKEN`), so bookings for one stylist run one at a time → expires overdue `PENDING` rows for that stylist → `CustomerService.findOrCreate` → inserts
   `booking` (`CONFIRMED` or `PENDING` with `expires_at`) and `booking_item` snapshots → `saveAndFlush`.
5. Postgres exclusion constraint `booking_no_overlap` is the last guard against any overlap (for example a future
   code path that skips the lock); `BookingService` maps that violation to `409 SLOT_TAKEN`. Without the lock in
   step 4, two same-moment inserts deadlock on this constraint and one request fails with a 500.
6. Response gives the booking summary and a one-time 32-byte manage token (`ManageTokens`); only its SHA-256 hex hash
   is stored (`booking.manage_token_hash`). `GET /api/public/bookings/{token}` and `POST .../cancel` look up by hash.

**Expiry:** `PendingExpiryJob` (`@Scheduled(fixedDelayString = "PT1M")`, enabled when `salondesk.jobs.enabled=true`)
calls `BookingService.expireOverdue(clock.instant())`, marking `PENDING` rows with `expires_at <= now` as `EXPIRED`.
Booking creation also expires stale pending rows for the target stylist inside its own transaction so a late job never
blocks a slot.

**Owner actions:** `/api/owner/**` endpoints read the salon id from the session (`TenantContext`), load the booking
with `WHERE id = ? AND salon_id = ?`, check the allowed status change, save.

## Tech stack

| Part | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.2.0 (Spring Framework 7; latest GA on 2026-12-08), Spring Web MVC, Spring Security 7.2, Spring Session JDBC, Spring Data JPA, Bean Validation, Flyway. The login rate limit is a small in-memory class (no extra library) |
| Database | PostgreSQL 16+ (local dev: Postgres 18; hosted: Neon or Supabase Postgres) with `btree_gist` |
| Frontend | React 18 + Vite + TypeScript, React Router, TanStack Query, plain CSS with design tokens |
| Tests | JUnit 5, AssertJ, Mockito, Spring Boot Test on a local Postgres test database, JaCoCo 0.8.16; Vitest + Testing Library |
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
