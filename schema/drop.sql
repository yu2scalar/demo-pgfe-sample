-- drop.sql - the reverse of create.sql: drop the sample's tables, with all their rows, and its
-- namespaces, through the PostgreSQL Frontend:
--   psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/drop.sql
-- ScalarDB's coordinator tables are kept: other applications on the same Cluster use them.
DROP TABLE IF EXISTS ordering.statements;
DROP TABLE IF EXISTS ordering.orders;
DROP SCHEMA IF EXISTS ordering;
DROP TABLE IF EXISTS inventory.items;
DROP SCHEMA IF EXISTS inventory;
DROP TABLE IF EXISTS customer.customers;
DROP SCHEMA IF EXISTS customer;
