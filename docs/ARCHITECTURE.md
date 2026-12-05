# AeroReserve Architecture

## 1. Layer overview

```
┌─────────────────────────────────────────────────────────────────┐
│                          Swing UI (ui)                          │
│  LoginFrame · MainFrame · AdminFrame · SearchPanel · dialogs    │
│  reusable components: Sidebar, FlightCard, SeatButton, Theme…   │
│  embedded HTTP server + JSON API + packaged single-page app     │
└───────────────────────────────┬─────────────────────────────────┘
                                │ method calls (no SQL)
┌───────────────────────────────▼─────────────────────────────────┐
│                      Controllers (controller)                   │
│  AuthController · FlightSearchController · BookingController    │
│  AdminController                                                │
└───────────────────────────────┬─────────────────────────────────┘
                                │ use cases
┌───────────────────────────────▼─────────────────────────────────┐
│                        Services (service)                       │
│  AuthService · FlightService · BookingService · PaymentService  │
│  AdminService · TicketService · NotificationService             │
│  DemoDataService                                                │
└───────────────────────────────┬─────────────────────────────────┘
                                │ persistence requests
┌───────────────────────────────▼─────────────────────────────────┐
│                           DAOs (dao)                            │
│  UserDAO · FlightDAO · SeatDAO · BookingDAO · PaymentDAO …      │
└───────────────────────────────┬─────────────────────────────────┘
                                │ JDBC + prepared statements
┌───────────────────────────────▼─────────────────────────────────┐
│                  SQLite (config.Database + SQL)                 │
└─────────────────────────────────────────────────────────────────┘
```

`AppContext` is the composition root. It constructs every DAO, service and controller once, holds
the signed-in user (session) and is passed to screens. This keeps constructors explicit and makes
testing straightforward.

`Bootstrap.initialize()`:

1. Ensures runtime directories (`data/`, `tickets/`, `outbox/`, `reports/`).
2. Opens/configures SQLite (`foreign_keys=ON`, WAL, busy timeout).
3. Executes `schema.sql` and `seed.sql` idempotently.
4. Seeds demo users and extends the rolling flight schedule.
5. Expires stale seat holds and reconciles inventory.
6. Seeds one sample confirmed booking on a brand-new database.

## 2. Package responsibilities

| Package | Responsibility |
|---------|----------------|
| `com.aeroreserve` | Entry point, bootstrap, composition root, smoke test |
| `config` | Properties, connection/transaction management, schema execution |
| `model` | Entities (`User`, `Flight`, `Booking`, …), enums, records/DTOs |
| `dao` | All SQL, row mapping, low-level persistence |
| `service` | Business rules, validation, pricing, transactions, PDF/notifications |
| `controller` | UI-facing API, authorisation checks, orchestrating services |
| `ui` | Frames, panels, dialogs, reusable Swing components |
| `ui.admin` | Administrator dashboard and management screens |
| `web` | Embedded HTTP server, JSON transport, browser sessions, static SPA assets |
| `utils` | Validation, PBKDF2 hashing, formatting, PNR generation, exceptions |

## 3. Key classes

### Configuration and persistence
- **`AppConfig`** — loads bundled `/config.properties`, then optional external `config.properties`.
- **`Database`** — JDBC URL, connection factory, `inTransaction(...)` with rollback.
- **`SchemaInitializer`** — splits and executes the SQL scripts; strips comment lines.
- **`DaoUtils`** — shared helpers for nullable columns, timestamps and generated keys.

### Booking and payment
- **`BookingService.createPendingBooking`** — validates the draft, reloads the flight and seats from
  the database, recalculates fares, claims seats atomically, decrements flight availability and
  inserts the booking, passengers and add-ons in one transaction.
- **`PaymentService.processPayment`** — validates payment input, records failed attempts, and on
  success assigns a unique PNR and confirms the booking in one transaction.
- **`BookingService.cancelBooking`** — pending bookings release seats without a refund row;
  confirmed bookings calculate the refund, release seats, update status and insert a cancellation
  audit row in one transaction.
- **`BookingService.expirePendingBookings`** — releases holds older than the configured window.
- **`TicketService`** — renders a PDF e-ticket with PDFBox.
- **`NotificationService`** — writes simulated e-mail messages to `outbox/`.

### Administration
- **`AdminService`** — flight/location/add-on management, reports, CSV export and protection rules.
- **`ReportDAO`** — dashboard aggregates, seven-day revenue and route revenue.

## 3a. Browser console

`Main --web` builds the same `AppContext` and starts `WebServer` on port 8085 by default.

- `WebServer` serves `/`, `/app.js` and `/styles.css` from the packaged `web` resources and mounts
  the JSON API under `/api`. Only known asset names are resolved, which blocks path traversal.
- `ApiHandler` maps HTTP methods and paths to the existing controllers and services; it contains
  transport concerns (JSON parsing, status codes, file downloads) but no business rules.
- `WebSessions` stores random 256-bit session tokens in memory, keyed to the signed-in `User`, with
  a twelve-hour expiry. The token travels in an HTTP-only, SameSite=Lax cookie.
- Administrator requests pass through an explicit role check before reaching `AdminController`.
- The SPA reuses the same deterministic payment, refund and seat-claim logic as the Swing client.

## 4. Main transactional flows

### Create booking (hold seats)

```
BookingController.createPendingBooking
  → BookingService.createPendingBooking
      validate user / draft / flight / passenger count
      reload each seat from DB and verify availability
      recalculate base fare, tax, airport fee, add-ons
      BEGIN
        UPDATE seats SET is_available = 0, booking_id = ? WHERE id = ? AND is_available = 1
        UPDATE flights SET available_seats = available_seats - ? WHERE … AND available_seats >= ?
        INSERT bookings (status = PENDING_PAYMENT, pnr = NULL)
        INSERT booking_passengers
        INSERT booking_addons
      COMMIT
```

If any seat claim fails, the whole transaction rolls back — no partial booking is possible.

### Payment and confirmation

```
PaymentService.processPayment
  validate pending status and hold window
  validate payment input (Luhn / expiry / CVV / UPI)
  if simulated decline:
      INSERT payments (status = FAILED)
      return failure (booking stays pending so the user can retry)
  else:
      BEGIN
        generate unique PNR
        UPDATE bookings SET status = CONFIRMED, pnr = ? WHERE id = ? AND status = PENDING_PAYMENT
        INSERT payments (status = SUCCESS)
      COMMIT
      reload confirmed booking
```

### Cancellation and refund

```
previewCancellation: rate = 90% (≥7d) / 75% (≥48h) / 50% (≥2h), closed under 2h
cancelBooking:
  pending  → UPDATE status = CANCELLED; release seats
  confirmed → UPDATE status = CANCELLED; release seats; INSERT cancellations
```

Seat release also increments `flights.available_seats` so inventory stays consistent.

## 5. Database design notes

- Flights are **dated departure rows**. The demo scheduler creates missing departures for today
  through six days ahead, so search always has current data.
- Each flight owns a generated seat map: 24 Business seats (4 abreast: A/C/D/F) and 150 Economy
  seats (6 abreast: A–F), with prices derived from the flight base fare.
- `bookings.pnr` is `NULL` until payment succeeds; the unique constraint allows multiple pending
  bookings without a PNR.
- `booking_passengers` references both the booking and the seat, with `UNIQUE(booking_id, seat_id)`.
- Payment attempts are append-only, which makes decline/retry history auditable.
- Cancellations store refund, fee, reason and timestamps for reporting.
- Foreign keys use `RESTRICT` for users/flights and `CASCADE` for seats belonging to a flight.

## 6. Concurrency and integrity

- SQLite is configured in WAL mode with a 5-second busy timeout.
- Seat claims use a conditional update; the loser of a race gets a validation error and can choose
  another seat.
- Inventory reconciliation recomputes `available_seats` from actual seat availability at startup.
- All multi-row writes use `Database.inTransaction`, which rolls back on any exception.
- UI work that may touch the database runs in `SwingWorker` where appropriate, keeping the event
  dispatch thread responsive.

## 7. Security

- Passwords are hashed with PBKDF2-HMAC-SHA256, 210,000 iterations, 16-byte random salt, 256-bit
  derived key and constant-time comparison.
- Login failures return the same message for unknown accounts and wrong passwords.
- All SQL uses prepared statements; no user input is concatenated into SQL.
- Role checks are enforced in services/controllers (`admin` flag / `User.isAdmin()`).
- Card numbers, CVVs and UPI handles are used only for simulation; only masked descriptions are
  stored.
- Database path and pricing rules are configuration, not hardcoded credentials.

## 8. Extensibility

The layering makes it easy to:

- Replace the simulated payment gateway with a real provider behind `PaymentService`.
- Swap SQLite for another JDBC database by changing `Database` and the SQL dialect.
- Add a REST controller layer without touching services or DAOs.
- Add new reports by extending `ReportDAO` and `AdminService`.
- Introduce new booking steps as separate cards in `BookingWizardDialog`.

## 9. Testing strategy

- `TestSupport` initialises a temporary SQLite database once per test JVM, applies the real schema
  and seeds the demo accounts/schedule.
- Unit tests cover security and validation primitives.
- Integration tests exercise authentication, search, booking, payment decline/retry, PNR, refund,
  cancellation, seat conflicts and administration against the real database.
- `SmokeTest` provides a non-GUI end-to-end verification for CI and the viva.
