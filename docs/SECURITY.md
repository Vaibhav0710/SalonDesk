# Security: SalonDesk

Date: 2026-12-08 · Status: login, sessions, CSRF, roles and login rate limit built (Task 4); the rest designed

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
- CSRF protection on for every POST/PUT/PATCH/DELETE, login included. The token sits in an HttpOnly `XSRF-TOKEN`
  cookie; the web app reads the same value from `GET /api/auth/csrf` and sends it in the `X-XSRF-TOKEN` header
  (the web app is on another subdomain, so it cannot read the API's cookie).
- Login rate limit: 5 tries per email per 15 min (a successful login resets it), kept in memory
  (`LoginRateLimiter`). **Not built yet:** the per-IP limit. It needs the real client IP from the reverse proxy
  (forwarded headers) first; without that every user would share the proxy's IP and one attacker could lock
  everyone out. Do it with the deployment work.
- Wrong password and unknown email give the same answer (`INVALID_CREDENTIALS`) after the same amount of work.
- A user with a temporary password (`must_change_password`) can only call `/api/auth/me`, `/password`, `/logout`
  until they change it (`403 PASSWORD_CHANGE_REQUIRED`).
- The session table stores the user id as the principal name, not the email.
- The platform admin is created at first start from `SALONDESK_ADMIN_EMAIL` / `SALONDESK_ADMIN_INITIAL_PASSWORD`
  if no account with that email exists; changing the env var later does not change an existing account.
- Role and salon come from `salon_member` at login and stay in the session until logout.
- New owner (and later staff) logins get a 14-character random temporary password (`SecureRandom`, no look-alike
  characters). It is shown once in the API response for the admin to hand over, stored only as a BCrypt hash, and
  must be changed at first login.
- Customers have no accounts. Their manage link carries a random 32-byte `SecureRandom` Base64-URL token (43 chars)
  returned once on booking creation; only its lower-case SHA-256 hex digest is stored in `booking.manage_token_hash`,
  and manage endpoints look up bookings exclusively by that hash.
- Online booking phone limits (built in Task 12): a blocked customer (`customer.blocked = true`) is refused with
  `403 PHONE_BLOCKED`, and a phone with 2 active upcoming bookings (`CONFIRMED`, or `PENDING` with `expires_at > now`,
  and `ends_at > now`) at that salon is refused with `409 TOO_MANY_BOOKINGS`. The per-IP limit for `/api/public/**`
  is still open and will be added with deployment (when forwarded client IPs are configured).

## Authorization

| Path | Who |
|---|---|
| `/api/public/**` | Anyone (rate-limited) |
| `/api/owner/**` | Logged-in `OWNER` of the salon in the session |
| `/api/staff/**` | Logged-in `STAFF`; sees only own bookings |
| `/api/admin/**` | `platform_admin` users only |
| Anything else | Denied (default deny) |

- **Tenant isolation:** the salon id comes from the session's `salon_member` row (`TenantContext.salonId()`),
  never from the URL or body.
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
