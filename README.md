# SalonDesk

Booking and day-calendar app for small salons.

Each salon gets its own booking link where customers pick a service, a stylist and a free time slot from their
phone. The owner runs the day from one calendar: walk-ins, confirmations, done / no-show, one-tap WhatsApp
reminders and simple revenue reports.

> **Status: in development.** Week 1 of about 5. The backend skeleton and database schema are done; login and
> salon setup are being built now. See [Progress](#progress).

## Why

Small salons usually take bookings by phone calls and WhatsApp and track them on paper. That leads to double-booked
stylists, no-shows nobody reminded, and no clear view of what the day earned. SalonDesk aims to fix exactly those
three problems, simply enough for a 1–6 chair salon to use from a phone.

## Features (v1)

**For customers**
- Public booking page per salon (`/s/<salon-name>`), no account needed
- Choose services → stylist (or "any available") → day → free time slot
- Private link to view or cancel the booking

**For salon owners**
- Day calendar with one column per stylist; add walk-in and phone bookings
- Confirm, cancel, reschedule, mark completed or no-show
- Services with prices and durations; staff with working hours, breaks and leave
- "Send on WhatsApp" buttons with ready-made confirmation and reminder messages
- Revenue by day, month, stylist and service (completed bookings only)

**Built in from the start**
- **No double booking**, enforced by the database itself (a PostgreSQL exclusion constraint), so two people booking
  the same slot at the same moment cannot both succeed
- Each salon's data is separated from every other salon's
- Prices always come from the server, never from the browser

Not in v1: online payments, automatic SMS/WhatsApp sending, other languages. See [Roadmap](#roadmap).

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Data JPA, Flyway, Bean Validation |
| Database | PostgreSQL 16+ |
| Frontend | React + Vite + TypeScript, TanStack Query, React Router |
| Tests | JUnit 5, AssertJ, Spring Boot Test, MockMvc, JaCoCo; Vitest, Testing Library, MSW |

One Spring Boot application (a modular monolith), not microservices: cheaper to host and simpler to run for small
businesses, while modules stay clearly separated inside the code. The reasons for each choice are in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Getting started

**You need:** Java 21, Maven 3.9+ and PostgreSQL 16+ with two databases: one for the app and an empty one whose name
ends in `_test` for the integration tests (set `SALONDESK_TEST_DB_URL` in `backend/.env`; the tests empty every table).

**Run the tests**

```bash
cd backend
mvn verify
```

Coverage reports: `backend/target/site/jacoco` (unit) and `backend/target/site/jacoco-it` (integration).

**Run the app**

1. Copy `backend/.env.example` to `backend/.env` and fill in your values (this file is git-ignored):

   | Variable | Meaning |
   |---|---|
   | `SALONDESK_DB_URL` | JDBC URL of your PostgreSQL database |
   | `SALONDESK_DB_USER`, `SALONDESK_DB_PASSWORD` | Database login |
   | `SALONDESK_ADMIN_EMAIL`, `SALONDESK_ADMIN_INITIAL_PASSWORD` | First platform admin (password must be changed at first login) |
   | `SALONDESK_ALLOWED_ORIGINS` | Web addresses allowed to call the API, comma-separated |

2. Start it:

   ```bash
   cd backend
   mvn spring-boot:run
   ```

3. Check http://localhost:8095/actuator/health returns `{"status":"UP"}`.

The app refuses to start if a required setting is missing and tells you which one.

**Frontend**

```bash
cd frontend
npm install
npm run dev
```

Run the frontend tests with `npm test`. The dev server listens on http://localhost:5173 and proxies `/api` to
http://localhost:8095.

## Project structure

```
backend/                Spring Boot app (package dev.vaibhavjain.salondesk)
  platform/             shared basics: config, auth, errors, money (no salon logic)
  salon/ staff/ catalog/ customer/ availability/ booking/ notify/ report/   feature modules (being built)
frontend/               React web app (owner screens and public booking page)
docs/                   product, architecture, database, security, design, style and testing docs
```

## Documentation

| Doc | What it covers |
|---|---|
| [PRD](docs/PRD.md) | Problem, users, requirements, success measures |
| [Architecture](docs/ARCHITECTURE.md) | Modules, data flow, stack, key decisions |
| [Database](docs/DATABASE.md) | Tables, the no-double-booking constraint, migrations |
| [Security](docs/SECURITY.md) | Login, salon data separation, rate limits, threats |
| [Design system](docs/DESIGN_SYSTEM.md) | Colours, type, components |
| [Code style](docs/CODE_STYLE.md) | Conventions |
| [Testing](docs/TESTING.md) | How to test and what must always be tested |
| [Blackbook](docs/BLACKBOOK.md) | Project report and decision log |
| [Week 1 plan](docs/plans/2026-12-08-week1-plan.md) | Current implementation plan |

## Progress

| Step | Status |
|---|---|
| Product, architecture and project docs | ✅ Done |
| Backend skeleton: config that fails fast, health check, test setup | ✅ Done |
| Database schema with no-double-booking constraint | ✅ Done |
| Login, salon setup, services, staff schedules | ✅ Done |
| Availability engine, booking API, public booking page, owner staff screen (services, shifts, breaks, leave) | ✅ Done (week 2) |
| Owner calendar, WhatsApp buttons, reports | Planned (week 3) |
| Deployment and demo salon | Planned (week 4) |

## Roadmap

After v1, and only if salons use it: automatic WhatsApp reminders, online deposits, Hindi and Marathi screens,
password reset by email.

## Author

Vaibhav Jain · [vaibhav-jain.dev](https://vaibhav-jain.dev/) · [GitHub](https://github.com/Vaibhav0710) ·
[LinkedIn](https://www.linkedin.com/in/-vaibhavjain)
