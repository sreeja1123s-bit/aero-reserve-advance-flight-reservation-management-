-- =====================================================================
-- AeroReserve - SQLite schema
-- Foreign keys, unique constraints and CHECK constraints keep the
-- reservation data consistent even if the UI misbehaves.
-- =====================================================================

CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    full_name     TEXT    NOT NULL,
    email         TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    phone         TEXT    NOT NULL,
    password_hash TEXT    NOT NULL,
    role          TEXT    NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    created_at    TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
);

CREATE TABLE IF NOT EXISTS locations (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    city         TEXT NOT NULL,
    airport_code TEXT NOT NULL UNIQUE COLLATE NOCASE,
    country      TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS flights (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    flight_number   TEXT    NOT NULL,
    airline         TEXT    NOT NULL,
    origin_id       INTEGER NOT NULL REFERENCES locations (id) ON DELETE RESTRICT,
    destination_id  INTEGER NOT NULL REFERENCES locations (id) ON DELETE RESTRICT,
    departure_time  TEXT    NOT NULL,
    arrival_time    TEXT    NOT NULL,
    duration_minutes INTEGER NOT NULL CHECK (duration_minutes > 0),
    base_price      REAL    NOT NULL CHECK (base_price > 0),
    business_seats  INTEGER NOT NULL DEFAULT 0 CHECK (business_seats >= 0),
    economy_seats   INTEGER NOT NULL DEFAULT 150 CHECK (economy_seats >= 0),
    available_seats INTEGER NOT NULL DEFAULT 0 CHECK (available_seats >= 0),
    status          TEXT    NOT NULL DEFAULT 'SCHEDULED'
                    CHECK (status IN ('SCHEDULED', 'DELAYED', 'CANCELLED', 'DEPARTED')),
    created_at      TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    UNIQUE (flight_number, departure_time),
    CHECK (origin_id <> destination_id)
);

CREATE TABLE IF NOT EXISTS seats (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    flight_id    INTEGER NOT NULL REFERENCES flights (id) ON DELETE CASCADE,
    seat_number  TEXT    NOT NULL,
    seat_class   TEXT    NOT NULL CHECK (seat_class IN ('ECONOMY', 'BUSINESS')),
    price        REAL    NOT NULL CHECK (price > 0),
    is_available INTEGER NOT NULL DEFAULT 1 CHECK (is_available IN (0, 1)),
    UNIQUE (flight_id, seat_number)
);

CREATE TABLE IF NOT EXISTS add_ons (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    code           TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    name           TEXT    NOT NULL,
    description    TEXT    NOT NULL,
    price          REAL    NOT NULL CHECK (price >= 0),
    per_passenger  INTEGER NOT NULL DEFAULT 1 CHECK (per_passenger IN (0, 1)),
    is_active      INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS bookings (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    pnr             TEXT    UNIQUE,
    user_id         INTEGER NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    flight_id       INTEGER NOT NULL REFERENCES flights (id) ON DELETE RESTRICT,
    status          TEXT    NOT NULL
                    CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'EXPIRED')),
    base_fare       REAL    NOT NULL CHECK (base_fare >= 0),
    taxes           REAL    NOT NULL CHECK (taxes >= 0),
    addon_total     REAL    NOT NULL DEFAULT 0 CHECK (addon_total >= 0),
    total_amount    REAL    NOT NULL CHECK (total_amount >= 0),
    passenger_count INTEGER NOT NULL CHECK (passenger_count > 0),
    contact_email   TEXT    NOT NULL,
    contact_phone   TEXT    NOT NULL,
    created_at      TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    updated_at      TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
);

CREATE TABLE IF NOT EXISTS booking_passengers (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    booking_id   INTEGER NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    full_name    TEXT    NOT NULL,
    age          INTEGER NOT NULL CHECK (age BETWEEN 1 AND 120),
    gender       TEXT    NOT NULL CHECK (gender IN ('MALE', 'FEMALE', 'OTHER')),
    email        TEXT    NOT NULL,
    phone        TEXT    NOT NULL,
    passport_no  TEXT,
    seat_id      INTEGER REFERENCES seats (id) ON DELETE SET NULL,
    seat_number  TEXT,
    seat_class   TEXT    CHECK (seat_class IN ('ECONOMY', 'BUSINESS')),
    ticket_price REAL    NOT NULL CHECK (ticket_price >= 0),
    UNIQUE (booking_id, seat_id)
);

CREATE TABLE IF NOT EXISTS booking_addons (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    booking_id   INTEGER NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    add_on_id    INTEGER NOT NULL REFERENCES add_ons (id) ON DELETE RESTRICT,
    add_on_name  TEXT    NOT NULL,
    quantity     INTEGER NOT NULL CHECK (quantity > 0),
    unit_price   REAL    NOT NULL CHECK (unit_price >= 0),
    amount       REAL    NOT NULL CHECK (amount >= 0),
    UNIQUE (booking_id, add_on_id)
);

CREATE TABLE IF NOT EXISTS payments (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    booking_id      INTEGER NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    method          TEXT    NOT NULL
                    CHECK (method IN ('CREDIT_CARD', 'DEBIT_CARD', 'NET_BANKING', 'UPI')),
    amount          REAL    NOT NULL CHECK (amount > 0),
    status          TEXT    NOT NULL CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    transaction_ref TEXT    NOT NULL UNIQUE,
    masked_detail   TEXT,
    paid_at         TEXT,
    created_at      TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
);

CREATE TABLE IF NOT EXISTS cancellations (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    booking_id       INTEGER NOT NULL UNIQUE REFERENCES bookings (id) ON DELETE CASCADE,
    status           TEXT    NOT NULL CHECK (status IN ('PROCESSED', 'REJECTED')),
    refund_amount    REAL    NOT NULL CHECK (refund_amount >= 0),
    cancellation_fee REAL    NOT NULL CHECK (cancellation_fee >= 0),
    reason           TEXT,
    requested_at     TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    processed_at     TEXT
);

CREATE INDEX IF NOT EXISTS idx_flights_route_date
    ON flights (origin_id, destination_id, departure_time);
CREATE INDEX IF NOT EXISTS idx_flights_departure
    ON flights (departure_time);
CREATE INDEX IF NOT EXISTS idx_seats_flight
    ON seats (flight_id, is_available);
CREATE INDEX IF NOT EXISTS idx_bookings_user
    ON bookings (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_bookings_flight
    ON bookings (flight_id, status);
CREATE INDEX IF NOT EXISTS idx_bookings_status
    ON bookings (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_passengers_booking
    ON booking_passengers (booking_id);
CREATE INDEX IF NOT EXISTS idx_payments_booking
    ON payments (booking_id);
