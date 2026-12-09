# Code style: SalonDesk

## General rule

Standard and simple first: plain code over clever code, one way of doing each thing in this project, comments only
for a non-obvious "why". If code needs a long explanation, simplify it instead.

## Java (backend)

**Formatting:** 4 spaces, max line length 120, one top-level class per file, imports without wildcards.

**Naming**
- Packages by feature: `dev.vaibhavjain.salondesk.booking`, not by layer.
- Classes: `BookingService`, `BookingController`, `BookingRepository`, `CreateBookingRequest`, `BookingResponse`.
- Tests: `<Class>Test` (unit), `<Class>IT` (integration, Spring context + the local Postgres test database).

**Structure inside a module**
```
booking/
  BookingController.java     HTTP only: validate input, call service, map to response
  BookingService.java        business rules, @Transactional boundaries
  BookingRepository.java     Spring Data JPA
  Booking.java               entity
  BookingStatus.java         enum with allowed transitions
  dto/                       request/response records
```

**Patterns to use**
- Java `record`s for DTOs and value objects (`Paise`, `TimeRange`).
- Constructor injection only (no field `@Autowired`).
- `@Enumerated(EnumType.STRING)` for every enum column.
- `java.time` only: `Instant` for stored times, `ZonedDateTime`/`LocalDate` in the salon's `ZoneId`, an injected
  `Clock` so tests control "now".
- Bean Validation on requests (`@NotBlank`, `@Pattern`, `@Size`), plus business checks in services.
- Small methods (under ~50 lines), early returns, named constants instead of magic numbers.

**Avoid**
- `System.out`, `printStackTrace`, swallowed exceptions.
- Entities returned from controllers (always map to DTOs).
- Comparing boxed numbers or UUIDs with `==`.
- `@Transactional` on controllers; calling another module's repository.

**Errors**
- Domain exceptions (`NotFoundException`, `SlotTakenException`, `InvalidStatusChangeException`) handled in one
  `@RestControllerAdvice` that returns `{ "code": "SLOT_TAKEN", "message": "That time was just booked." }`.
  No raw exception messages to clients.

**Logging**
- SLF4J, parameterized messages. INFO for business events (booking created, status changed) with ids only;
  WARN for rejected requests; ERROR with stack trace for unexpected failures. Mask phones.

**Dependencies:** add only what a requirement needs; versions managed by the Spring Boot parent.

## TypeScript / React (frontend)

- Prettier defaults (2 spaces, double quotes, semicolons), ESLint recommended + react-hooks.
- `strict: true` in `tsconfig`. No `any`.
- Components `PascalCase.tsx`, hooks `useThing.ts`, one component per file.
- Server data through TanStack Query hooks in `src/api/`; no fetch calls inside components.
- Styles: CSS modules + tokens from `src/styles/tokens.css`; no hard-coded colours.
- Format money and dates only through `src/lib/format.ts`.

## SQL (migrations)

- Lower-case snake_case names, explicit constraint names (`booking_no_overlap`), one change topic per migration.

## Commits

- Format `<type>: <description>`, type one of feat, fix, refactor, docs, test, chore, perf, ci.
- Author `Vaibhav0710`. Split work into logical commits
  (code + tests, config, docs).
