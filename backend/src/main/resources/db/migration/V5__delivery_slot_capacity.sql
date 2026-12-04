-- Delivery capacity (plan stage 9): how many orders are booked for each delivery date and time window.
-- Checkout adds one in the same transaction as the order, with a limit check, so two customers cannot
-- take the last place at the same moment. A cancelled order gives its place back.
CREATE TABLE delivery_slot_bookings (
    delivery_date    DATE        NOT NULL,
    delivery_window  VARCHAR(20) NOT NULL CHECK (delivery_window IN ('MORNING','AFTERNOON','EVENING','ANYTIME')),
    booked           INT         NOT NULL CHECK (booked >= 0),
    PRIMARY KEY (delivery_date, delivery_window)
);

-- 0 = no limit (the starting point; the admin can set one under Settings).
INSERT INTO store_settings(key, value) VALUES ('orders_per_delivery_window', '0');
