# PRD: SalonDesk v1

Date: 2026-12-08 · Owner: Vaibhav · Status: approved design, not built

## Problem

Small salons in India (1–6 chairs) take bookings by phone calls and WhatsApp messages and track them in a register or
in their head. That causes:
- double-booked stylists and long waits;
- no-shows nobody reminded;
- no clear view of who is free right now or what the day earned.

Big salon software exists, but it is built for chains, is in English-heavy self-serve flows, or needs setup effort a
small owner will not spend.

## Who it is for

| User | Needs |
|---|---|
| **Salon owner** | See today by stylist, add walk-ins, stop clashes, remind customers, know daily/monthly revenue |
| **Staff (stylist)** | See own appointments for the day |
| **Customer** | Book a service with a chosen stylist (or "any") in under a minute on a phone, no account |
| **Platform admin (Vaibhav)** | Create salons and owner accounts during setup, reset passwords, suspend a salon |

## Goals (v1)

1. A salon can run a full day from the owner calendar without the paper register.
2. Online bookings never clash with each other or with walk-ins.
3. Owners send confirmations and reminders in one tap through WhatsApp.
4. Hosting stays under ₹1,000/month until salons pay.

## Non-goals (v1)

Online payment or deposits · automatic WhatsApp API messages · SMS · reviews and ratings · loyalty, offers, coupons ·
inventory · GST invoices · native mobile apps · languages other than English · multi-branch chains ·
customer accounts or login.

## Functional requirements

**Setup (admin + owner)**
- FR1 Platform admin creates a salon (name, slug, phone, address, timezone) and its owner account with a temporary
  password; the owner must change it at first login.
- FR2 Owner edits salon settings: slot step (default 15 min), booking window (default 30 days), minimum notice
  (default 60 min), auto-confirm on/off, pending expiry (default 120 min).
- FR3 Owner manages services: name, category label, price (₹), duration (min), active flag.
- FR4 Owner manages staff: name, phone, active flag, which services each does, weekly working hours (several blocks
  per day, so breaks are gaps), and time off (date-time ranges).
- FR5 Owner can create staff logins; staff see only their own appointments.

**Public booking (customer)**
- FR6 Public page `/s/<slug>` shows the salon, its active services and prices.
- FR7 Customer picks one or more services, then a stylist who does all of them (or "any available"), then a day and
  a free start time. Only real free slots are shown.
- FR8 Customer enters name and Indian mobile number (10 digits) and books. Price and duration are computed on the
  server from the chosen services.
- FR9 Booking is `CONFIRMED` at once if auto-confirm is on, else `PENDING` until the owner confirms; a `PENDING`
  booking becomes `EXPIRED` after the salon's pending-expiry time and frees the slot.
- FR10 Customer gets a confirmation page with a private manage link to view or cancel (up to the minimum-notice time
  before the start).
- FR11 Two customers can never get the same stylist at overlapping times, even when booking at the same moment.

**Owner calendar**
- FR12 Day view with one column per active stylist; week view as a list.
- FR13 Owner adds a booking for a walk-in or phone customer (source `WALK_IN` / `PHONE`), with the same clash rules.
- FR14 Owner confirms, cancels, marks `COMPLETED` or `NO_SHOW`, and can reschedule (same clash rules).
- FR15 Owner can block a customer phone number from booking online.

**Messages**
- FR16 For each booking the owner gets "Send confirmation" and "Send reminder" buttons that open WhatsApp with the
  customer's number and a pre-filled message (salon name, service, stylist, date, time, manage link).

**Reports**
- FR17 Revenue per day and month from `COMPLETED` bookings only, split by stylist and by service.
- FR18 Counts of completed, cancelled and no-show bookings per period.

## Non-functional requirements

- **Mobile first:** public pages and owner calendar work on a 360 px wide Android phone on 4G.
- **Speed:** public slot list returns in under 500 ms for a salon with 6 stylists and 30 days of bookings.
- **Correctness:** clash prevention enforced in the database; money in paise; time zones handled explicitly.
- **Privacy:** a salon's data is visible only to that salon's users and the platform admin. Customer phones are
  masked in logs. Data stays in managed Postgres with daily backups.
- **Reliability:** a lost server must not lose bookings (database backups, restore tested once before first salon).
- **Cost:** under ₹1,000/month for the first salons (free/low tiers; see ARCHITECTURE).

## Pricing idea (to be tested with salons, not research)

- First 3 salons free for 2 months in exchange for feedback and permission to name them.
- Then ₹399/month or ₹3,999/year per salon, setup done by Vaibhav.

## Success measures

- 2 salons see a working demo in week 2 and give feedback.
- 3 pilot salons use it for real by the end of month 2.
- At least 1 salon pays at month 3.
- Zero double bookings and zero cross-salon data leaks reported.

## Roadmap

| Phase | Content |
|---|---|
| v1 (weeks 1–4, 20 h/week) | Everything above. Week 2: demo to 2 salons |
| v1.1 | Fixes from pilot feedback; password reset by email |
| v2 (only if salons pay) | Automatic WhatsApp reminders (Meta Cloud API), online deposit (Razorpay), Hindi/Marathi UI |
| Later | Extract `platform/` into a reusable template for the broker ledger project |

## Open questions

- Product domain name (e.g. salondesk.in) and whether "SalonDesk" is free to use as a brand.
- Where the backend runs: Oracle free VM vs a small paid host (decide in week 4).
- Whether salons want "any stylist" as the default choice or a named stylist.
- Final price after pilot feedback.
