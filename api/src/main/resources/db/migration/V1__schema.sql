CREATE TABLE products (
  id    uuid PRIMARY KEY,
  sku   text NOT NULL UNIQUE,
  name  text NOT NULL,
  price bigint NOT NULL CHECK (price >= 0),
  stock integer NOT NULL CHECK (stock >= 0)
);

CREATE TABLE orders (
  id              uuid PRIMARY KEY,
  idempotency_key text NOT NULL UNIQUE,
  request_hash    text NOT NULL,
  customer_email  text NOT NULL,
  status          text NOT NULL CHECK (status IN ('PENDING','CONFIRMED','CANCELLED')),
  total           bigint NOT NULL,
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX orders_status_created ON orders (status, created_at DESC);

CREATE TABLE order_items (
  order_id   uuid NOT NULL REFERENCES orders(id),
  product_id uuid NOT NULL REFERENCES products(id),
  quantity   integer NOT NULL CHECK (quantity > 0),
  unit_price bigint NOT NULL,
  PRIMARY KEY (order_id, product_id)
);

CREATE TABLE outbox (
  event_id     uuid PRIMARY KEY,
  event_type   text NOT NULL,
  payload      jsonb NOT NULL,
  created_at   timestamptz NOT NULL DEFAULT now(),
  published_at timestamptz
);
CREATE INDEX outbox_pending ON outbox (created_at) WHERE published_at IS NULL;
