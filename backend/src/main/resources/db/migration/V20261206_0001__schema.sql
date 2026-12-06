CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE users (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    first_name varchar(100) NOT NULL,
    last_name varchar(100) NOT NULL,
    email varchar(255) NOT NULL CHECK (email = lower(email)),
    password_hash varchar(255),
    role varchar(32) NOT NULL DEFAULT 'CUSTOMER' CHECK (role IN ('CUSTOMER', 'ADMIN', 'MANAGER')),
    avatar_key varchar(512),
    stripe_customer_id varchar(64),
    email_verified_at timestamptz,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);
CREATE UNIQUE INDEX ux_users_email_active ON users (email) WHERE deleted_at IS NULL;

-- Opaque refresh tokens, stored as SHA-256 hex. A family is one login; reusing a rotated token revokes the family.
CREATE TABLE refresh_tokens (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    user_id uuid NOT NULL REFERENCES users (id),
    family_id uuid NOT NULL,
    token_hash char(64) NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    replaced_by uuid REFERENCES refresh_tokens (id),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);

-- Two levels: parent_id NULL is a category, otherwise a subcategory (service rejects deeper nesting).
CREATE TABLE categories (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    parent_id uuid REFERENCES categories (id),
    name varchar(120) NOT NULL,
    slug varchar(140) NOT NULL,
    description text,
    image_url varchar(1024),
    position int NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);
CREATE UNIQUE INDEX ux_categories_slug_active ON categories (slug) WHERE deleted_at IS NULL;
CREATE INDEX ix_categories_parent ON categories (parent_id);

CREATE TABLE products (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    category_id uuid NOT NULL REFERENCES categories (id),
    name varchar(200) NOT NULL,
    slug varchar(220) NOT NULL,
    description text NOT NULL DEFAULT '',
    price_cents bigint NOT NULL CHECK (price_cents >= 0),
    currency char(3) NOT NULL DEFAULT 'usd' CHECK (currency = lower(currency)),
    stock int NOT NULL DEFAULT 0 CHECK (stock >= 0),
    images jsonb NOT NULL DEFAULT '[]',
    attributes jsonb NOT NULL DEFAULT '{}',
    layout jsonb,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);
CREATE UNIQUE INDEX ux_products_slug_active ON products (slug) WHERE deleted_at IS NULL;
CREATE INDEX ix_products_category ON products (category_id);
CREATE INDEX ix_products_price ON products (price_cents);
CREATE INDEX ix_products_name_trgm ON products USING gin (name gin_trgm_ops);
CREATE INDEX ix_products_description_trgm ON products USING gin (description gin_trgm_ops);

CREATE TABLE settings (
    key varchar(64) PRIMARY KEY,
    value jsonb NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);
INSERT INTO settings (key, value) VALUES ('product_layout', '{"blocks":[
  {"id":"gallery","type":"gallery","width":"half","props":{"style":"carousel"}},
  {"id":"buy","type":"buyBox","width":"half","props":{"showStock":true,"showWishlist":true}},
  {"id":"trust","type":"trustBadges","width":"full","props":{"items":["Free shipping over $50","30-day returns","Secure checkout"]}},
  {"id":"desc","type":"description","width":"half","props":{"title":"Description"}},
  {"id":"specs","type":"specs","width":"half","props":{"title":"Specifications"}},
  {"id":"related","type":"related","width":"full","props":{"title":"You may also like","limit":4}}
]}');

CREATE TABLE wishlist_items (
    user_id uuid NOT NULL REFERENCES users (id),
    product_id uuid NOT NULL REFERENCES products (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, product_id)
);

CREATE TABLE cart_items (
    user_id uuid NOT NULL REFERENCES users (id),
    product_id uuid NOT NULL REFERENCES products (id),
    quantity int NOT NULL CHECK (quantity > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, product_id)
);

CREATE TABLE orders (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    number bigint GENERATED ALWAYS AS IDENTITY (START WITH 1001) UNIQUE,
    user_id uuid NOT NULL REFERENCES users (id),
    status varchar(32) NOT NULL CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'PARTIALLY_REFUNDED', 'REFUNDED')),
    currency char(3) NOT NULL,
    subtotal_cents bigint NOT NULL CHECK (subtotal_cents >= 0),
    total_cents bigint NOT NULL CHECK (total_cents >= 0),
    refunded_cents bigint NOT NULL DEFAULT 0 CHECK (refunded_cents >= 0 AND refunded_cents <= total_cents),
    stripe_checkout_session_id varchar(255) UNIQUE,
    stripe_payment_intent_id varchar(255) UNIQUE,
    shipping_address jsonb,
    paid_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_orders_user ON orders (user_id, created_at DESC);
CREATE INDEX ix_orders_status ON orders (status, created_at DESC);

-- Line items snapshot name and price so later product edits never rewrite history.
CREATE TABLE order_items (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    order_id uuid NOT NULL REFERENCES orders (id),
    product_id uuid REFERENCES products (id),
    product_name varchar(200) NOT NULL,
    image_url varchar(1024),
    unit_price_cents bigint NOT NULL CHECK (unit_price_cents >= 0),
    quantity int NOT NULL CHECK (quantity > 0)
);
CREATE INDEX ix_order_items_order ON order_items (order_id);

CREATE TABLE refunds (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    order_id uuid NOT NULL REFERENCES orders (id),
    amount_cents bigint NOT NULL CHECK (amount_cents > 0),
    reason varchar(500),
    status varchar(16) NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED')),
    stripe_refund_id varchar(255) UNIQUE,
    created_by uuid REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_refunds_order ON refunds (order_id);

-- One row per Stripe event id: the webhook inserts first and skips duplicates, which makes delivery retries no-ops.
CREATE TABLE stripe_events (
    id varchar(255) PRIMARY KEY,
    type varchar(100) NOT NULL,
    received_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE data_requests (
    id uuid PRIMARY KEY DEFAULT uuidv7(),
    user_id uuid NOT NULL REFERENCES users (id),
    type varchar(16) NOT NULL CHECK (type IN ('EXPORT', 'DELETE')),
    status varchar(16) NOT NULL CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),
    result_key varchar(512),
    error varchar(1000),
    created_at timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz
);
CREATE INDEX ix_data_requests_user ON data_requests (user_id, created_at DESC);
