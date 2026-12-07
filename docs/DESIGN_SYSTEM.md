# Design system: SalonDesk

Date: 2026-12-08 · Status: direction set, no UI built yet

## Principles

1. **Phone first.** Designed at 360 px wide, then scaled up. Owners run the day on a phone at the counter.
2. **One job per screen.** Booking is a short step flow: services → stylist → time → details → done.
3. **Big touch targets** (min 44 × 44 px) and readable text (min 16 px body) for busy hands.
4. **Calm and clean, not flashy.** It must look trustworthy to a salon owner and work on cheap Android phones.
5. **Own assets only.** No images, video or icons hotlinked from other companies. Photos come from the salon itself.

## Colour tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| `--color-bg` | `#FAFAF9` | `#161514` | Page background |
| `--color-surface` | `#FFFFFF` | `#22201E` | Cards, sheets |
| `--color-text` | `#1C1917` | `#F5F5F4` | Main text |
| `--color-text-muted` | `#57534E` | `#A8A29E` | Secondary text |
| `--color-border` | `#E7E5E4` | `#3A3734` | Dividers, inputs |
| `--color-primary` | `#0F766E` | `#2DD4BF` | Main buttons, selected slot, links |
| `--color-primary-text` | `#FFFFFF` | `#042F2E` | Text on primary |
| `--color-accent` | `#BE185D` | `#F472B6` | Small highlights only (badges) |
| `--color-success` | `#15803D` | `#4ADE80` | Completed, confirmed |
| `--color-warning` | `#B45309` | `#FBBF24` | Pending |
| `--color-danger` | `#B91C1C` | `#F87171` | Cancel, no-show, errors |

Text and primary colours must meet WCAG AA contrast (4.5:1) on their background. Status is never shown by colour
alone: always a label too.

## Typography

- Font: Inter (self-hosted woff2), fallback `system-ui, sans-serif`.
- Scale: 14 (small/meta), 16 (body), 18 (lead), 20 (h3), 24 (h2), 30 (h1). Line height 1.5 body, 1.25 headings.
- Weights: 400 body, 600 labels and buttons, 700 headings.
- Prices shown as `₹1,250` (Indian grouping), times as `4:30 pm`, dates as `Tue, 15 Dec`.

## Spacing and layout

- Spacing scale (px): 4, 8, 12, 16, 24, 32, 48.
- Content max width 640 px for public pages; owner calendar uses full width.
- Radius: 8 px inputs and buttons, 12 px cards. Shadows: one soft level for cards and sheets.

## Components and states

| Component | Notes |
|---|---|
| Button | Primary, secondary (outline), danger, ghost. States: default, hover, pressed, disabled, loading (spinner + keeps width) |
| Input / phone input | Label above, helper or error below; phone input fixed `+91` prefix, 10 digits |
| Service card | Name, duration, price, checkbox; selected state uses primary border |
| Stylist picker | "Any available" first, then stylists with initials avatar |
| Slot grid | Day chips (scrollable) + time buttons; taken times are not shown at all |
| Booking card | Time range, customer, services, status badge, action menu |
| Calendar day view | One column per stylist, 15-min grid lines, now-line; on phones, swipe between stylists |
| Status badge | Pending (warning), Confirmed (primary), Completed (success), No-show / Cancelled (danger), Expired (muted) |
| Empty state | One sentence + one action ("No bookings today. Add a walk-in") |
| Toast | Short result messages; errors stay until dismissed |

## Icons

Lucide icons (MIT licence), bundled, 20 px default, `currentColor`.

## Accessibility

- All inputs have labels; focus ring visible (2 px primary outline).
- Full keyboard use on desktop; logical tab order in the booking flow.
- Respect `prefers-reduced-motion` and `prefers-color-scheme`.

## Generated outputs

- WhatsApp message text (built by `notify`), plain and short, e.g.:
  `Hi Priya, your booking at Demo Studio is confirmed: Haircut with Ravi, Tue 15 Dec, 4:30 pm. Manage: <link>`
