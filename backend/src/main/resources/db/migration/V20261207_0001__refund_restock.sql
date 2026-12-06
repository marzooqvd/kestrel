ALTER TABLE refunds ADD COLUMN restock boolean NOT NULL DEFAULT false;
ALTER TABLE orders ADD COLUMN restocked_at timestamptz;
