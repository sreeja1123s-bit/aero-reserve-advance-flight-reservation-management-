# Screenshots Checklist

Use this checklist for the project report, presentation and viva. Capture at 100% zoom in a window
large enough to show the full layout (recommended: 1440×900 or larger).

## Passenger portal

| # | Screen | What to show | Suggested file name |
|---|--------|--------------|---------------------|
| 1 | Login | Blue hero panel, sign-in card, demo-account quick fill | `01-login.png` |
| 2 | Registration | Validation hints, password rules, create-account action | `02-register.png` |
| 3 | Flight search | From/To/date/passengers form with results heading | `03-search.png` |
| 4 | Search results | Two or more flight cards with fare, times, seats left | `04-results.png` |
| 5 | Passenger details | Contact card plus passenger form(s) | `05-passengers.png` |
| 6 | Seat map | Business and Economy cabins, selected and occupied seats | `06-seats.png` |
| 7 | Add-ons | Service cards, checkboxes, live fare summary | `07-addons.png` |
| 8 | Review | Itinerary, passengers, seats, extras and fare breakdown | `08-review.png` |
| 9 | Payment | Method selector and amount payable panel | `09-payment.png` |
| 10 | Payment declined | Visible error message and “Retry payment” button | `10-declined.png` |
| 11 | Confirmation | Success icon, PNR, seats, amount paid, e-ticket path | `11-confirmation.png` |
| 12 | My bookings | Table with PNR, route, departure, status and total | `12-bookings.png` |
| 13 | Booking details | Full itinerary, passengers, payment and cancellation block | `13-details.png` |
| 14 | Refund preview | Dialog with refund percentage, fee and confirmation prompt | `14-refund.png` |
| 15 | PDF e-ticket | Generated ticket opened in a PDF viewer | `15-ticket.png` |

## Administrator console

| # | Screen | What to show | Suggested file name |
|---|--------|--------------|---------------------|
| 16 | Dashboard | Six KPI cards, revenue chart and top routes | `16-dashboard.png` |
| 17 | Flights | Inventory table with availability and status | `17-flights.png` |
| 18 | Add/Edit flight | Route, schedule, fare, capacity and status form | `18-flight-editor.png` |
| 19 | Booking register | Search/filter toolbar and booking table | `19-admin-bookings.png` |
| 20 | Passenger register | Flattened manifest with seats and fares | `20-passengers.png` |
| 21 | Cancellations | Refund, fee, reason and processed timestamp | `21-cancellations.png` |
| 22 | Airports & extras | Airport list and add-on catalog side by side | `22-catalog.png` |

## Browser console (optional)

| # | Screen | What to show | Suggested file name |
|---|--------|--------------|---------------------|
| 15a | Web login | Split hero + sign-in card at `http://localhost:8085` | `15a-web-login.png` |
| 15b | Web search | Search card and live flight results | `15b-web-search.png` |
| 15c | Web booking wizard | Seat map inside the modal | `15c-web-seats.png` |
| 15d | Web admin | Dashboard KPI cards, chart and recent bookings | `15d-web-admin.png` |

## Technical evidence

| # | Item | What to show | Suggested file name |
|---|------|--------------|---------------------|
| 23 | Database schema | Tables/relationships in DB Browser for SQLite | `23-database.png` |
| 24 | Automated tests | Terminal output: `Tests run: 22, Failures: 0` | `24-tests.png` |
| 25 | Smoke test | Terminal output: `SMOKE TEST RESULT: PASS` | `25-smoke-test.png` |
| 26 | Project structure | IDE package explorer showing the layers | `26-structure.png` |
| 27 | CSV report | Exported report opened in Excel/LibreOffice | `27-csv-report.png` |
| 28 | Generated files | `tickets/`, `outbox/` and `reports/` folders | `28-artifacts.png` |

## Capture tips

- Use the demo passenger for screens 1–15 and the administrator for 16–22.
- For screen 10, use UPI `fail@upi` (or a card ending `0002`) to trigger a decline.
- For screen 14, book a flight several days ahead so the 75–90% refund band is shown.
- For screen 23, open `data/aeroreserve.db` with
  [DB Browser for SQLite](https://sqlitebrowser.org/) and expand the table list.
- Keep the window title visible where possible; it identifies the application and role.
- Redact any personal e-mail addresses if the report will be published publicly.
