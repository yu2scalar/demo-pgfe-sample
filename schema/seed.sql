-- seed.sql - the sample data, written through the PostgreSQL Frontend as one ScalarDB transaction:
--   psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/seed.sql
-- Rows that already exist are kept (ON CONFLICT DO NOTHING), so it can be run again.
-- customer_id 901 and 902 and item_id 901 are left for local/try.sh.
BEGIN;
INSERT INTO customer.customers (customer_id, name, credit_limit, credit_total) VALUES
  (1, 'alice', 100000, 0),
  (2, 'bob',    50000, 0),
  (3, 'carol',  10000, 0)
ON CONFLICT DO NOTHING;
INSERT INTO inventory.items (item_id, name, price, stock) VALUES
  (1, 'pen',       100, 100),
  (2, 'notebook',  300,  50),
  (3, 'eraser',     80, 200),
  (4, 'ruler',     150,  30),
  (5, 'stapler',   900,  10)
ON CONFLICT DO NOTHING;
COMMIT;
