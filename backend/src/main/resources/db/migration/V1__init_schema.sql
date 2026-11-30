-- =====================================================================
-- Aachi's — chocolates and gifts store
-- Flyway migration V1: initial schema (PostgreSQL 16)
-- Conventions: UUID keys, timestamptz (UTC), NUMERIC(12,2) for LKR,
-- soft delete via status/active flags, snapshots on orders.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Users and auth
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(254) NOT NULL,           -- stored lower-case by the app
    password_hash   VARCHAR(100) NOT NULL,
    first_name      VARCHAR(80)  NOT NULL,
    last_name       VARCHAR(80),
    phone           VARCHAR(20),
    role            VARCHAR(20)  NOT NULL DEFAULT 'CUSTOMER'
                    CHECK (role IN ('CUSTOMER','ADMIN')),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                    CHECK (status IN ('ACTIVE','DISABLED')),
    email_verified  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_users_email ON users(lower(email));

CREATE TABLE password_reset_tokens (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(100) NOT NULL UNIQUE,      -- store hash, never the raw token
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 2. Delivery zones (Colombo first) — referenced by addresses and orders
-- ---------------------------------------------------------------------
CREATE TABLE delivery_zones (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(80)   NOT NULL UNIQUE,    -- "Colombo 7", "Dehiwala"
    fee             NUMERIC(12,2) NOT NULL CHECK (fee >= 0),
    lead_time_days  SMALLINT      NOT NULL DEFAULT 1 CHECK (lead_time_days >= 0),
    display_order   INT           NOT NULL DEFAULT 0,
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- Dates the shop cannot deliver (poya days, holidays, fully booked days)
CREATE TABLE delivery_blackout_dates (
    blackout_date  DATE PRIMARY KEY,
    reason         VARCHAR(120)
);

CREATE TABLE addresses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    label           VARCHAR(40),                      -- "Home", "Amma's place"
    recipient_name  VARCHAR(120) NOT NULL,
    phone           VARCHAR(20)  NOT NULL,
    line1           VARCHAR(160) NOT NULL,
    line2           VARCHAR(160),
    city            VARCHAR(80)  NOT NULL,
    zone_id         UUID REFERENCES delivery_zones(id),
    landmark        VARCHAR(160),
    is_default      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_addresses_user ON addresses(user_id);
CREATE UNIQUE INDEX uq_addresses_one_default ON addresses(user_id) WHERE is_default;

-- ---------------------------------------------------------------------
-- 3. Catalogue
-- ---------------------------------------------------------------------
CREATE TABLE categories (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id         UUID REFERENCES categories(id),
    name              VARCHAR(80)  NOT NULL,
    slug              VARCHAR(100) NOT NULL UNIQUE,
    tagline           VARCHAR(120),                   -- "Sweet little moments"
    description       TEXT,
    image_key         VARCHAR(255),                   -- object storage key (uploaded art)
    icon_key          VARCHAR(60),                    -- predefined fallback icon
    display_order     INT     NOT NULL DEFAULT 0,
    show_on_homepage  BOOLEAN NOT NULL DEFAULT TRUE,
    show_in_menu      BOOLEAN NOT NULL DEFAULT TRUE,
    active            BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (parent_id IS NULL OR parent_id <> id)
);
CREATE INDEX idx_categories_parent ON categories(parent_id);
CREATE INDEX idx_categories_home ON categories(display_order) WHERE active AND show_on_homepage;

CREATE TABLE occasions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name           VARCHAR(80)  NOT NULL,            -- "Birthday", "Anniversary"
    slug           VARCHAR(100) NOT NULL UNIQUE,
    icon_key       VARCHAR(60),
    display_order  INT     NOT NULL DEFAULT 0,
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE products (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name               VARCHAR(160) NOT NULL,
    slug               VARCHAR(180) NOT NULL UNIQUE,
    short_description  VARCHAR(200),                  -- "Hand-finished Belgian pralines"
    description        TEXT,
    brand              VARCHAR(80),
    -- price, SKU and stock live on product_variants (every product has >= 1 variant)
    tag_label         VARCHAR(30),                   -- "Bestseller", "New"
    status             VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                       CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','ARCHIVED')),
    featured           BOOLEAN NOT NULL DEFAULT FALSE,
    gift_wrappable     BOOLEAN NOT NULL DEFAULT TRUE,
    perishable         BOOLEAN NOT NULL DEFAULT FALSE,  -- chocolates: keep cool, short shelf life
    rating_avg         NUMERIC(2,1) NOT NULL DEFAULT 0,
    rating_count       INT NOT NULL DEFAULT 0,
    search_vector      TSVECTOR GENERATED ALWAYS AS (
                         setweight(to_tsvector('simple', coalesce(name,'')), 'A') ||
                         setweight(to_tsvector('simple', coalesce(brand,'')), 'B') ||
                         setweight(to_tsvector('simple', coalesce(short_description,'')), 'C')
                       ) STORED,
    version            BIGINT NOT NULL DEFAULT 0,     -- JPA optimistic locking
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_products_status ON products(status);
CREATE INDEX idx_products_featured ON products(featured) WHERE status = 'ACTIVE';
CREATE INDEX idx_products_search ON products USING GIN(search_vector);

-- Sellable sizes/options. A single-size product has one default variant.
CREATE TABLE product_variants (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id         UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    name               VARCHAR(80)  NOT NULL,          -- "12 pieces", "30 cm", "Standard"
    sku                VARCHAR(60)  NOT NULL UNIQUE,
    price              NUMERIC(12,2) NOT NULL CHECK (price >= 0),
    compare_at_price   NUMERIC(12,2) CHECK (compare_at_price IS NULL OR compare_at_price > price),
    stock_on_hand      INT NOT NULL DEFAULT 0 CHECK (stock_on_hand >= 0),   -- final safeguard
    low_stock_alert    INT NOT NULL DEFAULT 3,
    weight_grams       INT,
    display_order      INT     NOT NULL DEFAULT 0,
    is_default         BOOLEAN NOT NULL DEFAULT FALSE,
    active             BOOLEAN NOT NULL DEFAULT TRUE,
    version            BIGINT  NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (product_id, name)
);
CREATE INDEX idx_variants_product ON product_variants(product_id, display_order);
CREATE UNIQUE INDEX uq_variants_one_default ON product_variants(product_id) WHERE is_default;
CREATE INDEX idx_variants_low_stock ON product_variants(stock_on_hand) WHERE active AND stock_on_hand <= low_stock_alert;

CREATE TABLE product_categories (
    product_id   UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    category_id  UUID NOT NULL REFERENCES categories(id),
    sort_order   INT  NOT NULL DEFAULT 0,
    PRIMARY KEY (product_id, category_id)
);
CREATE INDEX idx_product_categories_cat ON product_categories(category_id);

CREATE TABLE product_occasions (
    product_id   UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    occasion_id  UUID NOT NULL REFERENCES occasions(id),
    PRIMARY KEY (product_id, occasion_id)
);
CREATE INDEX idx_product_occasions_occ ON product_occasions(occasion_id);

CREATE TABLE product_images (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id     UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    object_key     VARCHAR(255) NOT NULL,
    alt_text       VARCHAR(160),
    display_order  INT     NOT NULL DEFAULT 0,
    is_primary     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_product_images_product ON product_images(product_id, display_order);
CREATE UNIQUE INDEX uq_product_images_primary ON product_images(product_id) WHERE is_primary;

-- ---------------------------------------------------------------------
-- 4. Homepage content
-- ---------------------------------------------------------------------
CREATE TABLE banners (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eyebrow           VARCHAR(80),                    -- "Thoughtful gifts · Beautiful chocolates"
    title             VARCHAR(120) NOT NULL,
    highlight         VARCHAR(60),                    -- italic rose word: "smile."
    subtitle          VARCHAR(255),
    cta_label         VARCHAR(40),
    target_url        VARCHAR(255),
    desktop_image_key VARCHAR(255),
    mobile_image_key  VARCHAR(255),
    placement         VARCHAR(20) NOT NULL DEFAULT 'HERO'
                      CHECK (placement IN ('HERO','PROMO')),
    display_order     INT NOT NULL DEFAULT 0,
    starts_at         TIMESTAMPTZ,
    ends_at           TIMESTAMPTZ,
    active            BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (ends_at IS NULL OR starts_at IS NULL OR ends_at > starts_at)
);

CREATE TABLE collections (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name           VARCHAR(120) NOT NULL,            -- "Little things they'll love"
    slug           VARCHAR(140) NOT NULL UNIQUE,
    eyebrow        VARCHAR(80),
    description    VARCHAR(255),
    display_order  INT     NOT NULL DEFAULT 0,
    show_on_homepage BOOLEAN NOT NULL DEFAULT FALSE,
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE collection_products (
    collection_id  UUID NOT NULL REFERENCES collections(id) ON DELETE CASCADE,
    product_id     UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    sort_order     INT  NOT NULL DEFAULT 0,
    PRIMARY KEY (collection_id, product_id)
);

-- ---------------------------------------------------------------------
-- 5. Cart
-- ---------------------------------------------------------------------
CREATE TABLE carts (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID REFERENCES users(id) ON DELETE CASCADE,
    guest_token_hash   VARCHAR(100) UNIQUE,           -- hash of HttpOnly cookie value
    status             VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                       CHECK (status IN ('ACTIVE','CONVERTED','MERGED','ABANDONED')),
    gift_wrap          BOOLEAN NOT NULL DEFAULT FALSE,
    gift_message       VARCHAR(150),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (user_id IS NOT NULL OR guest_token_hash IS NOT NULL)
);
CREATE UNIQUE INDEX uq_carts_active_user ON carts(user_id) WHERE status = 'ACTIVE' AND user_id IS NOT NULL;

CREATE TABLE cart_items (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cart_id     UUID NOT NULL REFERENCES carts(id) ON DELETE CASCADE,
    variant_id  UUID NOT NULL REFERENCES product_variants(id),
    quantity    INT  NOT NULL CHECK (quantity BETWEEN 1 AND 50),
    added_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (cart_id, variant_id)
);

-- Later release (customer accounts). Table kept so no migration is needed then.
CREATE TABLE wishlist_items (
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id  UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    added_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, product_id)
);

-- ---------------------------------------------------------------------
-- 6. Orders
-- ---------------------------------------------------------------------
CREATE SEQUENCE order_number_seq START 10001;

CREATE TABLE orders (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number          VARCHAR(20) NOT NULL UNIQUE
                          DEFAULT ('AC-' || nextval('order_number_seq')),
    user_id               UUID REFERENCES users(id),            -- NULL for guest orders
    tracking_token_hash   VARCHAR(100) NOT NULL,                -- for secure "view my order" links

    -- buyer (who pays) snapshot
    buyer_name            VARCHAR(120) NOT NULL,
    buyer_email           VARCHAR(254) NOT NULL,
    buyer_phone           VARCHAR(20)  NOT NULL,

    -- recipient / delivery snapshot (gift may go to someone else)
    recipient_name        VARCHAR(120) NOT NULL,
    recipient_phone       VARCHAR(20)  NOT NULL,
    ship_line1            VARCHAR(160) NOT NULL,
    ship_line2            VARCHAR(160),
    ship_city             VARCHAR(80)  NOT NULL,
    ship_landmark         VARCHAR(160),
    zone_id               UUID REFERENCES delivery_zones(id),
    zone_name             VARCHAR(80)  NOT NULL,                -- snapshot
    delivery_date         DATE         NOT NULL,
    delivery_window       VARCHAR(20)  CHECK (delivery_window IN ('MORNING','AFTERNOON','EVENING','ANYTIME')),
    delivery_notes        VARCHAR(255),

    -- gifting
    gift_wrap             BOOLEAN NOT NULL DEFAULT FALSE,
    gift_message          VARCHAR(150),
    hide_prices           BOOLEAN NOT NULL DEFAULT TRUE,        -- no invoice in the gift box

    -- money (all server-calculated)
    subtotal              NUMERIC(12,2) NOT NULL CHECK (subtotal >= 0),
    discount_total        NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (discount_total >= 0),
    gift_wrap_fee         NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (gift_wrap_fee >= 0),
    delivery_fee          NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (delivery_fee >= 0),
    grand_total           NUMERIC(12,2) NOT NULL CHECK (grand_total >= 0),
    currency              CHAR(3) NOT NULL DEFAULT 'LKR',

    payment_method        VARCHAR(20) NOT NULL DEFAULT 'COD'
                          CHECK (payment_method IN ('COD','PAYHERE')),
    -- Order lifecycle only. Payment status lives in payments, delivery status in deliveries.
    status                VARCHAR(30) NOT NULL DEFAULT 'PLACED'
                          CHECK (status IN ('PENDING_PAYMENT','PLACED','CONFIRMED','PACKED','COMPLETED','CANCELLED')),
    cancel_reason         VARCHAR(255),
    idempotency_key       VARCHAR(80) UNIQUE,                   -- duplicate checkout protection
    placed_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    version               BIGINT NOT NULL DEFAULT 0,
    CHECK (grand_total = subtotal - discount_total + gift_wrap_fee + delivery_fee)
);
CREATE INDEX idx_orders_user ON orders(user_id, placed_at DESC);
CREATE INDEX idx_orders_status ON orders(status, delivery_date);
CREATE INDEX idx_orders_delivery_date ON orders(delivery_date);
CREATE INDEX idx_orders_buyer_phone ON orders(buyer_phone);

CREATE TABLE order_items (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id      UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id    UUID REFERENCES products(id),        -- nullable: history survives product removal
    variant_id    UUID REFERENCES product_variants(id),
    product_name  VARCHAR(160) NOT NULL,               -- snapshot
    variant_name  VARCHAR(80)  NOT NULL,               -- snapshot, e.g. "12 pieces"
    sku           VARCHAR(60)  NOT NULL,               -- snapshot
    image_key     VARCHAR(255),                        -- snapshot
    unit_price    NUMERIC(12,2) NOT NULL CHECK (unit_price >= 0),
    quantity      INT NOT NULL CHECK (quantity > 0),
    line_total    NUMERIC(12,2) NOT NULL,
    CHECK (line_total = unit_price * quantity)
);
CREATE INDEX idx_order_items_order ON order_items(order_id);

-- One history table for all three lifecycles of an order.
CREATE TABLE order_status_history (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id     UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    lifecycle    VARCHAR(10) NOT NULL CHECK (lifecycle IN ('ORDER','PAYMENT','DELIVERY')),
    from_status  VARCHAR(30),
    to_status    VARCHAR(30) NOT NULL,
    note         VARCHAR(255),
    visible_to_customer BOOLEAN NOT NULL DEFAULT TRUE,  -- drives the /track timeline
    actor_id     UUID REFERENCES users(id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_order_status_history_order ON order_status_history(order_id, created_at);

-- ---------------------------------------------------------------------
-- 7. Payments (COD now, PayHere later)
-- ---------------------------------------------------------------------
CREATE TABLE payments (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id           UUID NOT NULL REFERENCES orders(id),
    method             VARCHAR(20) NOT NULL CHECK (method IN ('COD','PAYHERE')),
    amount             NUMERIC(12,2) NOT NULL CHECK (amount >= 0),
    currency           CHAR(3) NOT NULL DEFAULT 'LKR',
    -- COD: PENDING -> COLLECTED -> SETTLED (cash handed to store) | DISPUTED | WRITTEN_OFF
    -- PayHere (later): PENDING -> PROCESSING -> PAID | FAILED | CANCELLED -> REFUNDED
    status             VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                       CHECK (status IN ('PENDING','PROCESSING','PAID','COLLECTED','SETTLED','DISPUTED',
                                         'WRITTEN_OFF','FAILED','CANCELLED','REFUNDED')),
    gateway_reference  VARCHAR(120) UNIQUE,
    collected_by       VARCHAR(120),                   -- COD: courier / rider name
    collected_amount   NUMERIC(12,2),
    paid_at            TIMESTAMPTZ,
    version            BIGINT NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_payments_order ON payments(order_id);
CREATE INDEX idx_payments_status ON payments(status);

CREATE TABLE payment_webhook_events (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    gateway          VARCHAR(20)  NOT NULL,
    event_reference  VARCHAR(120) NOT NULL,
    payment_id       UUID REFERENCES payments(id),
    payload          JSONB        NOT NULL,
    processed        BOOLEAN      NOT NULL DEFAULT FALSE,
    received_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (gateway, event_reference)                 -- idempotent notification handling
);

-- ---------------------------------------------------------------------
-- 8. Delivery (manual courier)
-- ---------------------------------------------------------------------
CREATE TABLE deliveries (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id        UUID NOT NULL UNIQUE REFERENCES orders(id),
    courier_name    VARCHAR(80),
    tracking_ref    VARCHAR(80),
    rider_phone     VARCHAR(20),
    cost_to_store   NUMERIC(12,2),                     -- what the courier charges us
    -- created with the order; FAILED can go back to OUT_FOR_DELIVERY (re-attempt) or RETURNED
    status          VARCHAR(20) NOT NULL DEFAULT 'NOT_ARRANGED'
                    CHECK (status IN ('NOT_ARRANGED','ARRANGED','OUT_FOR_DELIVERY','DELIVERED','FAILED','RETURNED')),
    attempts        SMALLINT NOT NULL DEFAULT 0,
    dispatched_at   TIMESTAMPTZ,
    delivered_at    TIMESTAMPTZ,
    notes           VARCHAR(255),
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_deliveries_status ON deliveries(status);

-- ---------------------------------------------------------------------
-- 9. Inventory ledger
-- ---------------------------------------------------------------------
CREATE TABLE inventory_transactions (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    variant_id     UUID NOT NULL REFERENCES product_variants(id),
    order_id       UUID REFERENCES orders(id),
    order_item_id  UUID REFERENCES order_items(id),
    movement       VARCHAR(20) NOT NULL
                   CHECK (movement IN ('RESTOCK','SALE','CANCEL_RETURN','ADJUSTMENT','DAMAGED','EXPIRED')),
    quantity       INT NOT NULL CHECK (quantity <> 0),  -- negative = stock out
    stock_after    INT NOT NULL CHECK (stock_after >= 0),
    reason         VARCHAR(255),
    actor_id       UUID REFERENCES users(id),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (movement NOT IN ('SALE','CANCEL_RETURN') OR order_item_id IS NOT NULL),
    CHECK (movement <> 'SALE' OR quantity < 0),
    CHECK (movement <> 'CANCEL_RETURN' OR quantity > 0)
);
CREATE INDEX idx_inventory_tx_variant ON inventory_transactions(variant_id, created_at DESC);
-- At most one SALE and one CANCEL_RETURN per order line: retried cancellations cannot restore twice.
CREATE UNIQUE INDEX uq_inventory_tx_line_movement ON inventory_transactions(order_item_id, movement)
    WHERE movement IN ('SALE','CANCEL_RETURN');

-- ---------------------------------------------------------------------
-- 10. Store settings, newsletter, audit
-- ---------------------------------------------------------------------
CREATE TABLE store_settings (
    key         VARCHAR(60) PRIMARY KEY,
    value       VARCHAR(255) NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE newsletter_subscribers (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email            VARCHAR(254) NOT NULL,
    subscribed       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_newsletter_email ON newsletter_subscribers(lower(email));

CREATE TABLE admin_audit_log (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id     UUID REFERENCES users(id),
    action       VARCHAR(60) NOT NULL,               -- "PRODUCT_UPDATED", "ORDER_CANCELLED"
    entity_type  VARCHAR(40) NOT NULL,
    entity_id    UUID,
    details      JSONB,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_entity ON admin_audit_log(entity_type, entity_id);

-- ---------------------------------------------------------------------
-- 11. Seed data
-- ---------------------------------------------------------------------
INSERT INTO store_settings(key, value) VALUES
  ('gift_wrap_fee',            '350.00'),
  ('free_delivery_threshold',  '7500.00'),
  ('gift_message_max_length',  '150'),
  ('order_cutoff_hour',        '14'),      -- orders after 2 pm move to next delivery day
  ('cod_enabled',              'true'),
  ('payhere_enabled',          'false');

INSERT INTO delivery_zones(name, fee, lead_time_days, display_order)
SELECT 'Colombo ' || n, 400.00, 1, n FROM generate_series(1, 15) AS n;
INSERT INTO delivery_zones(name, fee, lead_time_days, display_order) VALUES
  ('Dehiwala', 500.00, 1, 16), ('Nugegoda', 500.00, 1, 17), ('Rajagiriya', 500.00, 1, 18);

INSERT INTO categories(name, slug, tagline, icon_key, display_order) VALUES
  ('Chocolates',   'chocolates',   'Sweet little moments', 'chocolate', 1),
  ('Gift boxes',   'gift-boxes',   'Ready to delight',     'gift',      2),
  ('Teddy bears',  'teddy-bears',  'Hugs that last',       'teddy',     3),
  ('Gift hampers', 'gift-hampers', 'Made to impress',      'hamper',    4),
  ('Sweet treats', 'sweet-treats', 'Everyday favourites',  'candy',     5);

INSERT INTO occasions(name, slug, display_order) VALUES
  ('Birthday','birthday',1), ('Anniversary','anniversary',2), ('Thank you','thank-you',3),
  ('Just because','just-because',4), ('Valentine''s','valentines',5), ('Congratulations','congratulations',6);
