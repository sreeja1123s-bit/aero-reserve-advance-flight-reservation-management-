-- Reference data loaded on every start. INSERT OR IGNORE keeps it idempotent.
INSERT OR IGNORE INTO locations (city, airport_code, country) VALUES
    ('New Delhi', 'DEL', 'India'),
    ('Mumbai', 'BOM', 'India'),
    ('Bengaluru', 'BLR', 'India'),
    ('Chennai', 'MAA', 'India'),
    ('Kolkata', 'CCU', 'India'),
    ('Hyderabad', 'HYD', 'India'),
    ('Goa', 'GOI', 'India'),
    ('Dubai', 'DXB', 'United Arab Emirates'),
    ('Singapore', 'SIN', 'Singapore'),
    ('London', 'LHR', 'United Kingdom');

INSERT OR IGNORE INTO add_ons (code, name, description, price, per_passenger, is_active) VALUES
    ('BAGGAGE', 'Extra Checked Baggage', 'Add 10 kg of extra checked baggage to your allowance.', 750.00, 1, 1),
    ('MEAL', 'In-flight Meal', 'A freshly prepared vegetarian meal served on board.', 450.00, 1, 1),
    ('INSURANCE', 'Travel Insurance', 'Trip protection covering delays and baggage loss (simulated).', 499.00, 1, 1),
    ('PRIORITY', 'Priority Boarding', 'Board first and settle in with extra cabin space.', 350.00, 1, 1),
    ('LOUNGE', 'Airport Lounge Access', 'Relax in the departure lounge with refreshments before your flight.', 900.00, 0, 1);
