# AeroReserve — Flight Reservation Management System

A complete desktop flight-reservation application built with **Java 17+, Swing and SQLite**. It was
created as a B.Tech academic project and covers the full airline workflow: authentication, flight
search, seat selection, passenger details, add-ons, simulated payment, PNR generation, PDF e-tickets,
booking management, cancellations/refunds and an administrator console with reports.

The project uses a layered architecture (`UI → Controller → Service → DAO → SQLite`), prepared
statements everywhere, transactional booking writes, PBKDF2 password hashing and reusable Swing
components with a modern blue-and-white airline theme.
## Contributors
- Sreeja (`sreeja1123s-bit`)
-
---

## 1. Features

### Passenger portal (desktop Swing UI and browser console)
- Register and sign in with hashed passwords and role-based access.
- Search flights by origin, destination, date and passenger count.
- Browse upcoming departures and live seat availability.
- Five-step booking wizard: passengers → seats → extras → review → payment.
- Interactive seat map with Economy and Business cabins, live seat occupancy and auto-select.
- Optional add-ons (baggage, meals, insurance, priority boarding, lounge).
- Automatic fare calculation (base fare + 12% tax + airport fee + extras).
- Simulated payment using Credit Card, Debit Card, Net Banking or UPI.
- Deterministic decline paths to demonstrate payment failure and retry.
- PNR assigned only after successful payment; seats are held for 15 minutes while paying.
- Download a professional PDF e-ticket.
- Booking history, PNR search, booking details and cancellation with refund preview.
- Abandoned pending bookings release their seats automatically.

### Administrator console
- Operations dashboard: revenue, confirmed bookings, today's bookings, refunds, users, upcoming flights.
- Revenue chart for the last seven days and top routes by revenue.
- Recent bookings and passenger register.
- Flight inventory CRUD with automatic seat-map generation.
- Capacity/fare protection once a flight has booking history.
- Airport (location) management.
- Add-on catalog management (enable/disable).
- Booking register with search and status filters.
- Administrator cancellation with refund audit.
- Cancellation and refund history.
- CSV report export.

### Browser console
- Runs on an embedded JDK HTTP server at `http://localhost:8085` — no external web container.
- Responsive single-page interface with the same flights, seats, payments, bookings, refunds and
  administrator reports as the desktop application.
- JSON API shared with the Swing client, so every interface follows the same business rules.
- HTTP-only session cookie, twelve-hour expiry, role checks on every administrator endpoint.
- Static assets are packaged inside the runnable jar; no Node.js or CDN is required.

### Engineering
- Maven build, runnable fat jar and Maven Wrapper.
- SQLite schema with foreign keys, unique constraints, indexes and seed data.
- Prepared statements and rollback-safe transactions.
- Conditional seat claim (`UPDATE seats … WHERE is_available = 1`) prevents double booking.
- PBKDF2-HMAC-SHA256 passwords (210,000 iterations, random salt, constant-time comparison).
- JUnit 5 tests for hashing, validation, authentication, search, booking, payment retry, cancellation,
  seat conflicts and administration.
- Headless smoke test (`--smoke-test`) that exercises the complete workflow.

---

## 2. Demo accounts

| Role | Email | Password |
|------|-------|----------|
| Administrator | `admin@aeroreserve.com` | `Admin@123` |
| Passenger | `demo@aeroreserve.com` | `User@123` |

The accounts, 10 airports, 5 add-ons and a rolling seven-day flight schedule are seeded
automatically on first launch.

### Simulated payment test data

| Input | Result |
|-------|--------|
| Card `4111 1111 1111 1111`, any future expiry, any 3-digit CVV | Approved |
| Card ending `0002` (must pass Luhn) | Declined |
| UPI `fail@upi` | Declined |
| Net banking user `failuser` | Declined |
| UPI `demo@upi` or any valid UPI ID | Approved |

No real payment is processed and card numbers/CVVs are never stored. Only a masked summary such as
`VISA •••• 1111` is persisted.

---

## 3. Requirements

- **JDK 17 or newer** (tested with JDK 25)
- Windows, macOS or Linux with a desktop environment
- Maven is optional because the Maven Wrapper is included
- No external database server is required — SQLite is embedded

---

## 4. Run the application

From the project root:

### Windows (PowerShell / CMD)

```powershell
.\mvnw.cmd clean package
java -jar target\aeroreserve.jar
```

### macOS / Linux

```bash
./mvnw clean package
java -jar target/aeroreserve.jar
```

If Maven is installed globally, `mvn clean package` works as well.

### Browser console on port 8085

The same jar can serve a complete browser interface:

```powershell
java -jar target\aeroreserve.jar --web
```

Open **http://localhost:8085**. The server listens on `127.0.0.1` only.

```powershell
java -jar target\aeroreserve.jar --web --port 8086
java -jar target\aeroreserve.jar --web --port=8086
```

The browser console includes passenger registration/login, flight search, the five-step booking
wizard, simulated payment with retry, e-ticket download, booking history, cancellation/refund
preview, and administrator dashboards for flights, bookings, passengers, cancellations and CSV
exports.

### IDE

- **IntelliJ IDEA**: open the folder as a Maven project, set JDK 17+, run `com.aeroreserve.Main`.
- **Eclipse**: *Import → Existing Maven Project*, run `Main`.
- **VS Code**: install *Extension Pack for Java*, open the folder, run `Main`.

On first launch the application creates:

```
data/aeroreserve.db     SQLite database
tickets/                generated PDF e-tickets
outbox/                 simulated confirmation/cancellation messages
reports/                exported CSV reports
```

---

## 5. Verify the build

```powershell
# Unit and integration tests (22 tests)
.\mvnw.cmd test

# Full build — produces target\aeroreserve.jar
.\mvnw.cmd clean package

# Browser console on http://localhost:8085
java -jar target\aeroreserve.jar --web

# End-to-end console check: login, search, hold seat, pay, ticket, cancel, refund
java -jar target\aeroreserve.jar --smoke-test

# Command-line help
java -jar target\aeroreserve.jar --help
```

The smoke test prints a `[PASS]` line for each check and exits with status `0` on success.

---

## 6. Project structure

```
areo space reserve/
├── pom.xml
├── mvnw / mvnw.cmd
├── .mvn/wrapper/
├── config.properties.example
├── README.md
├── .gitignore
├── docs/
│   ├── ARCHITECTURE.md
│   └── SCREENSHOTS.md
└── src/
    ├── main/
    │   ├── java/com/aeroreserve/
    │   │   ├── Main.java                 entry point + CLI flags
    │   │   ├── Bootstrap.java            startup orchestration
    │   │   ├── AppContext.java           composition root and session
    │   │   ├── SmokeTest.java            end-to-end console verification
    │   │   ├── config/                   AppConfig, Database, SchemaInitializer
    │   │   ├── model/                    entities, enums, records, DTOs
    │   │   ├── dao/                      JDBC data access (prepared statements)
    │   │   ├── service/                  business rules and transactions
    │   │   ├── controller/               UI-facing use-case APIs
    │   │   ├── ui/                       frames, panels and dialogs
    │   │   │   ├── components/           reusable Swing components
    │   │   │   └── admin/                administrator screens
    │   │   ├── web/                      embedded HTTP server and JSON API
    │   │   └── utils/                    validation, hashing, formatting, PDF helpers
    │   └── resources/
    │       ├── config.properties
    │       ├── database/
    │       │   ├── schema.sql
    │       │   └── seed.sql
    │       └── web/                      browser console (HTML, CSS, JavaScript)
    └── test/java/com/aeroreserve/        JUnit 5 tests and shared fixture
```

---

## 7. Architecture

```
Swing UI (ui)
   ↓ user actions
Controllers (controller)          ← AppContext / session
   ↓ use cases
Services (service)                ← validation, pricing, transactions, PDF
   ↓ persistence
DAOs (dao)                        ← prepared statements, row mapping
   ↓
SQLite (config/Database + schema.sql)
```

- **UI** never executes SQL. Screens call controllers and display results.
- **Controllers** expose small, intention-revealing methods and enforce the signed-in user.
- **Services** own business rules: fare calculation, seat claims, payment simulation, refunds,
  ticket/notification generation and administrative constraints.
- **DAOs** own all SQL and map rows to model objects.
- **Database** provides connections with `PRAGMA foreign_keys=ON`, WAL mode and a busy timeout,
  plus a transaction helper that rolls back on failure.
- **AppContext** is the composition root; the same object graph is shared by all screens.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for class responsibilities, transaction flows
and design decisions.

---

## 8. Database

The schema is defined in [`src/main/resources/database/schema.sql`](src/main/resources/database/schema.sql)
and created automatically. Reference data lives in
[`src/main/resources/database/seed.sql`](src/main/resources/database/seed.sql).

| Table | Purpose |
|-------|---------|
| `users` | Registered passengers and administrators (PBKDF2 password hashes only) |
| `locations` | Airports/cities served |
| `flights` | Dated departures, fares, capacity and status |
| `seats` | Generated seat map per flight with cabin, price and availability |
| `bookings` | Reservation header, PNR, totals, contact details, status |
| `booking_passengers` | Passenger manifest linked to bookings and seats |
| `booking_addons` | Selected ancillary services and charged amounts |
| `add_ons` | Add-on catalog (baggage, meal, insurance, etc.) |
| `payments` | Simulated payment attempts with masked details and transaction reference |
| `cancellations` | Refund, cancellation fee, reason and processing timestamps |

Key integrity rules:

- Foreign keys are enforced by SQLite.
- `UNIQUE(email)` on users; `UNIQUE(airport_code)` on locations.
- `UNIQUE(flight_number, departure_time)` prevents duplicate departures.
- `UNIQUE(flight_id, seat_number)` prevents duplicate seats.
- `UNIQUE(booking_id, seat_id)` in the passenger table prevents the same seat being sold twice.
- A booking PNR is `NULL` until payment succeeds.
- Seat availability is updated in the same transaction as the booking and cancellation.

### Reset the demo database

Stop the application, then delete `data/aeroreserve.db` (and optionally the generated `tickets/`,
`outbox/` and `reports/` folders). The next launch recreates the schema, demo accounts and schedule.

---

## 9. Configuration

Defaults are bundled in `src/main/resources/config.properties` and can be overridden by creating
`config.properties` next to the runnable jar (start from `config.properties.example`).

| Key | Default | Meaning |
|-----|---------|---------|
| `database.path` | `data/aeroreserve.db` | SQLite database location |
| `tickets.dir` | `tickets` | PDF e-ticket output |
| `outbox.dir` | `outbox` | Simulated notification output |
| `reports.dir` | `reports` | CSV report output |
| `tax.rate` | `0.12` | Tax rate applied to base fare |
| `airport.fee` | `250` | Airport fee per passenger |
| `business.multiplier` | `2.5` | Business-class fare multiplier |
| `pending.hold.minutes` | `15` | Payment hold window |
| `max.passengers` | `9` | Maximum passengers per booking |
| `currency.symbol` | `₹` | Display currency |

Database credentials are not hardcoded because SQLite is an embedded file database.

---

## 10. Booking rules and business logic

- **Seat pricing:** Economy = flight base fare; Business = base fare × 2.5.
- **Taxes:** 12% of base fare plus ₹250 airport fee per passenger.
- **PNR:** six characters, assigned only after successful payment; unique across bookings.
- **Hold window:** a pending booking holds its seats for 15 minutes. Expired holds are released at
  startup, before payment and when the passenger list refreshes.
- **Payment:** all inputs are validated (Luhn, expiry, CVV, UPI format). Declines keep the booking
  pending so the passenger can retry with another method.
- **Refund policy** (confirmed bookings, cancellation closes 2 hours before departure):

  | Time before departure | Refund |
  |-----------------------|--------|
  | 7 days or more | 90% |
  | 48 hours to 7 days | 75% |
  | 2 to 48 hours | 50% |

- **Cancellation:** pending bookings release seats without a refund record; confirmed bookings
  create a cancellation audit row and a refund record.
- **Admin protection:** capacity and base fare cannot change once a flight has bookings; flights with
  booking history cannot be deleted.

---

## 11. Testing

```
Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Coverage includes:

- PBKDF2 hashing, salted hashes, malformed hashes.
- Email, phone, password, card, CVV, expiry, UPI and name validation.
- Registration, login, wrong password, duplicate email and admin login.
- Flight search for a seeded route.
- Pending booking, seat hold, declined payment, successful retry, PNR and e-ticket.
- Refund calculation, cancellation and seat release.
- Seat conflict rejection and cross-user booking privacy.
- Admin flight create/update/delete, duplicate departure rejection, dashboard stats, revenue,
  passenger records and CSV export.
- Protection against deleting flights with booking history.

Tests use a temporary SQLite database and never touch `data/aeroreserve.db`.

---

## 12. Screenshots checklist

A complete checklist for the project report and viva is in
[`docs/SCREENSHOTS.md`](docs/SCREENSHOTS.md). Suggested captures:

1. Login screen (with demo credentials visible).
2. Registration screen.
3. Flight search form with results.
4. Flight card / selection.
5. Passenger details step.
6. Seat map with selected seats.
7. Add-ons and fare summary.
8. Booking review.
9. Payment screen.
10. Payment declined state (retry).
11. Booking confirmation with PNR.
12. My bookings list.
13. Booking details and e-ticket.
14. Cancellation/refund preview.
15. PDF e-ticket.
16. Admin dashboard.
17. Flight inventory / add flight dialog.
18. Booking register.
19. Passenger register.
20. Cancellations and refunds.
21. Airports and extras management.
22. CSV report opened in Excel.
23. Database schema in a SQLite browser.
24. Terminal output of `--smoke-test` and `mvn test`.

---

## 13. Troubleshooting

| Symptom | Resolution |
|---------|------------|
| `Database has not been initialised` | Launch through `Main`, not a screen class directly. |
| No flights found | The rolling schedule was generated for today → +6 days; pick a future date or run the app again. |
| `The 15-minute payment window expired` | The hold elapsed; return to search and book again. |
| PDF does not open | A PDF viewer is required. The file is still available under `tickets/`. |
| Application folder not writable | Move the project to a writable folder or set `database.path` to a writable location. |
| Java version error | Install JDK 17+ and ensure `java -version` reports 17 or newer. |
| Maven Wrapper download blocked | Use a global Maven installation: `mvn clean package`. |

---

## 14. Academic notes

- **Paradigm:** object-oriented, layered, SOLID-oriented design.
- **Patterns:** MVC-style separation, DAO, composition root, DTO/record, service layer.
- **Security:** PBKDF2 password hashing, prepared statements, role checks, no stored card/CVV data.
- **Integrity:** foreign keys, unique constraints, transactional seat claims and inventory updates.
- **Portability:** single SQLite file and a self-contained runnable jar.

This is a simulated academic system. No real airline inventory, payment gateway or personal data is
used.
