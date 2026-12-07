# Security: SalonDesk

Date: 2026-12-08 · Status: designed, not built

## Secrets

| Secret | Where it lives |
|---|---|
| DB URL, user, password | Env vars `SALONDESK_DB_URL`, `SALONDESK_DB_USER`, `SALONDESK_DB_PASSWORD` |
| Platform admin bootstrap | `SALONDESK_ADMIN_EMAIL`, `SALONDESK_ADMIN_INITIAL_PASSWORD` (used once; must be changed at first login) |
| Allowed web origins | `SALONDESK_ALLOWED_ORIGINS` (not secret, but required) |

- Local values in `backend/.env`, which is git-ignored. `application.yml` holds only `${...}` references.
- The app fails at startup if a required variable is missing.
- Never log: passwords, session ids, manage tokens, full phone numbers (mask as `******1234`).

## Authentication

- Owners, staff and the platform admin log in with email + password (BCrypt through Spring's
  `DelegatingPasswordEncoder`). Minimum password length 10.
- Server-side sessions in Postgres (Spring Session JDBC). Cookie: `HttpOnly`, `Secure`, `SameSite=Lax`, 12 h idle
  timeout. Session id changes at login.
- CSRF protection on for all state-changing owner endpoints (cookie-to-header token for the SPA).
- Login rate limit: 5 failed tries per email per 15 min and per IP, then a wait.
- Customers have no accounts. Their manage link carries a random 32-byte token; only its SHA-256 hash is stored.

## Authorization

| Path | Who |
|---|---|
| `/api/public/**` | Anyone (rate-limited) |
| `/api/owner/**` | Logged-in `OWNER` of the salon in the session |
| `/api/staff/**` | Logged-in `STAFF`; sees only own bookings |
| `/api/admin/**` | `platform_admin` users only |
| Anything else | Denied (default deny) |

- **Tenant isolation:** the salon id comes from the session's `salon_member` row, never from the URL or body.
  Every query on salon data filters by it. Cross-salon access returns 404 (not 403, so ids are not confirmed).
- Status changes follow an allowed-transition table (e.g. `COMPLETED` cannot go back to `PENDING`).
- A `SUSPENDED` salon's public page and owner login are blocked.

## Sensitive data

- Customer names and phone numbers (personal data under India's DPDP Act 2023). Used only to run the booking;
  never sold or shared; owner can delete a customer who has no future bookings.
- Data in transit: HTTPS only (HSTS on). Data at rest: provider-encrypted managed Postgres.

## Network exposure

- Backend listens on 8095; in production only the reverse proxy / platform HTTPS endpoint is public.
- CORS allows only `SALONDESK_ALLOWED_ORIGINS`. Actuator exposes `health` only.

## Third parties and what they get

| Service | Data |
|---|---|
| Postgres host (Neon/Supabase) | All app data |
| Cloudflare Pages | Static SPA files only; no customer data |
| WhatsApp | Nothing from the server. The owner's own phone sends the message the owner chose to send |

## Threats and mitigations

| Threat | Mitigation |
|---|---|
| Someone blocks a salon's day with fake online bookings | Rate limit per IP and phone, max 2 active future bookings per phone, pending expiry, owner can block a phone |
| Two people book the same slot at once | Postgres exclusion constraint |
| Price tampering | Price and duration always loaded from DB |
| One salon reads another's data | Tenant from session only + cross-salon tests on every owner endpoint |
| Self-promotion to admin | Roles are set only by the platform admin or the owner (for staff); never from signup input |
| Guessing booking ids | UUIDs + ownership checks; manage links use hashed random tokens |
| Leaked error details | Global handler returns a short message + error code; stack traces only in server logs |
| Stolen session | HttpOnly cookie, CSRF token, idle timeout, logout invalidates the session |

## Hard rules

- Never accept `salon_id`, role, price or duration from a client request.
- Never weaken or drop `booking_no_overlap`.
- Never commit `.env` or any real credential; never reuse the tutorial's keys.
- Never expose actuator endpoints other than `health`.

## If a secret leaks

1. Rotate it at the provider (DB password, admin password) at once.
2. Update the env var on the server and restart.
3. If it reached git history, rewrite history only after asking Vaibhav, and treat the secret as burned anyway.
4. Add a dated incident entry to `docs/BLACKBOOK.md`.
