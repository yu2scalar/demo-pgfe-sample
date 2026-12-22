-- create.sql - the sample's namespaces, tables and indexes, and ScalarDB's coordinator tables, made
-- through the PostgreSQL Frontend of ScalarDB Cluster (README.md, step 1):
--   psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/create.sql
--
-- In the PostgreSQL Frontend a schema is a ScalarDB namespace, and CREATE TABLE makes a ScalarDB table
-- in the Cluster's storage. The first column of the primary key becomes the table's partition key, the
-- others its clustering key. Each index covers one column.
--
-- Run it once. To make the tables again, run schema/drop.sql first: CREATE INDEX fails with
-- DB-CORE-10055 when the index already exists, even with IF NOT EXISTS.

-- ScalarDB's coordinator tables (the state of each transaction). Nothing happens if they exist.
CREATE COORDINATOR TABLES;

CREATE SCHEMA IF NOT EXISTS customer;
CREATE TABLE IF NOT EXISTS customer.customers (
  customer_id  INT NOT NULL,
  name         TEXT,
  credit_limit BIGINT,
  credit_total BIGINT,
  PRIMARY KEY (customer_id)
);
CREATE INDEX ON customer.customers (name);

CREATE SCHEMA IF NOT EXISTS inventory;
CREATE TABLE IF NOT EXISTS inventory.items (
  item_id INT NOT NULL,
  name    TEXT,
  price   BIGINT,
  stock   INT,
  PRIMARY KEY (item_id)
);
CREATE INDEX ON inventory.items (name);

CREATE SCHEMA IF NOT EXISTS ordering;
CREATE TABLE IF NOT EXISTS ordering.orders (
  order_id     TEXT NOT NULL,
  customer_id  INT,
  created_at   BIGINT,
  status       TEXT,
  total_amount BIGINT,
  PRIMARY KEY (order_id)
);
CREATE INDEX ON ordering.orders (customer_id);
CREATE INDEX ON ordering.orders (created_at);

-- primary key (order_id, line_no): partition key order_id, clustering key line_no
CREATE TABLE IF NOT EXISTS ordering.statements (
  order_id   TEXT NOT NULL,
  line_no    INT NOT NULL,
  item_id    INT,
  qty        INT,
  unit_price BIGINT,
  PRIMARY KEY (order_id, line_no)
);
CREATE INDEX ON ordering.statements (item_id);
