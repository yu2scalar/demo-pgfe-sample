# setup: make the tables and import them into ScalarDB

`setup-db.sh` prepares the sample's database. Run it once, before you add the storages to ScalarDB
Cluster ([README step 3](../README.md#3-add-the-storages-to-scalardb-cluster-and-restart-it)).

**It does not use ScalarDB Cluster.** The script connects only to the PostgreSQL database. The Cluster
does not have to be running, and it does not have to know the database yet.

## What it does

| Step | Tool | What it makes |
|---|---|---|
| 1. Create the tables, and put in the sample data | `psql` | the schemas and tables of [`schema/<namespace>.sql`](../schema), with plain PostgreSQL DDL; the rows of [`schema/seed/<namespace>.sql`](../schema/seed) |
| 2. Import them into ScalarDB, and make the coordinator table | ScalarDB Schema Loader | `scalardb.metadata`, with the four tables; `coordinator.state` |

The tables are ScalarDB tables. After step 2, write to them only through ScalarDB (the PostgreSQL
Frontend). Plain `psql` would bypass ScalarDB's transactions, so use it only to read.

[`drop-db.sh`](#starting-again-drop-dbsh) does the reverse: it drops the tables and their rows.

## What you need

- `psql`, `java` (17 or later), `curl` and `jq`.
- The database, `db_pgfe_sample` (or another name in `DB_NAME`), created with collation C and owned
  by the user that the script connects as. See [README step 1](../README.md#1-create-the-database).
- Internet access, the first time. The script downloads the Schema Loader 3.20.2 into `.tools/` at
  the root of the repository.

## Settings: setup/db.env

```sh
cp setup/db.env.example setup/db.env && chmod 600 setup/db.env
vi setup/db.env      # replace every <...>; README.md step 2 has an example
```

| Variable | Meaning |
|---|---|
| `DB_HOST`, `DB_PORT` | the PostgreSQL server (port 5432 if not set) |
| `DB_NAME` | the database (`db_pgfe_sample`) |
| `DB_USER`, `DB_PASSWORD` | the user that owns the database |

`setup/db.env` is not in git. To use another file, run `DB_ENV=<file> setup/setup-db.sh`.

## Run it

```sh
setup/setup-db.sh
```

The output:

```text
== 1. tables
customer: schema/customer.sql
inventory: schema/inventory.sql
ordering: schema/ordering.sql
customer: sample data, schema/seed/customer.sql
inventory: sample data, schema/seed/inventory.sql
== 2. import into ScalarDB, coordinator
[main] INFO com.scalar.db.schemaloader.SchemaOperator - Importing the table customers in the namespace customer succeeded
[main] INFO com.scalar.db.schemaloader.SchemaOperator - Importing the table items in the namespace inventory succeeded
[main] INFO com.scalar.db.schemaloader.SchemaOperator - Importing the table orders in the namespace ordering succeeded
[main] INFO com.scalar.db.schemaloader.SchemaOperator - Importing the table statements in the namespace ordering succeeded
[main] INFO com.scalar.db.schemaloader.SchemaOperator - Creating the coordinator tables succeeded
setup-db OK. Next: add the storages to ScalarDB Cluster and restart it (README.md, step 3).
```

## Each step

### 1. Create the tables, and put in the sample data

The script runs `schema/customer.sql`, `schema/inventory.sql` and `schema/ordering.sql` in the
database. Each makes the schema of its namespace and its tables. The DDL uses
`CREATE ... IF NOT EXISTS`, so a table that exists is kept as it is.

Then it puts in the sample data, with plain `psql`, before the tables are imported into ScalarDB:

| Namespace | Rows |
|---|---|
| `customer` | customers 1 `alice` (credit limit 100000), 2 `bob` (50000), 3 `carol` (10000) |
| `inventory` | items 1 `pen` (price 100, stock 100), 2 `notebook` (300, 50), 3 `eraser` (80, 200), 4 `ruler` (150, 30), 5 `stapler` (900, 10) |

- There are no orders. Place them through the API.
- The data goes in only when the tables are not imported into ScalarDB yet. On a second run, the
  script prints `sample data skipped (... is already imported into ScalarDB)`, because a `psql`
  insert into an imported table would bypass ScalarDB.
- `SEED=0 setup/setup-db.sh` leaves the data out.
- IDs 901 and 902 are left for [`local/try.sh`](../local/try.sh).

### 2. Import into ScalarDB, and make the coordinator table

The Schema Loader turns the tables into ScalarDB tables. It adds ScalarDB's transaction metadata columns
to them and records them in `scalardb.metadata`. The tables to import are listed in
[`schema/import.json`](../schema/import.json). It then makes ScalarDB's coordinator table.

The script gives the Schema Loader these settings. It writes them to a temporary file (mode 600) and
deletes the file at the end. `<...>` comes from `setup/db.env`.

```properties
scalar.db.transaction_manager=consensus-commit
scalar.db.consensus_commit.isolation_level=READ_COMMITTED
scalar.db.storage=multi-storage
scalar.db.multi_storage.storages=customer,inventory,ordering
scalar.db.multi_storage.storages.customer.storage=jdbc
scalar.db.multi_storage.storages.customer.contact_points=jdbc:postgresql://<DB_HOST>:<DB_PORT>/<DB_NAME>
scalar.db.multi_storage.storages.customer.username=<DB_USER>
scalar.db.multi_storage.storages.customer.password=<DB_PASSWORD>
# ... the same four lines for inventory and ordering (the same database) ...
scalar.db.multi_storage.namespace_mapping=customer:customer,inventory:inventory,ordering:ordering,coordinator:ordering
scalar.db.multi_storage.default_storage=ordering
```

These are the same storages and namespace mapping that you add to the Cluster in
[README step 3](../README.md#3-add-the-storages-to-scalardb-cluster-and-restart-it), so the
Cluster finds the tables and the coordinator table where the Schema Loader made them.

## Running it again

You can run the script again at any time. What exists is kept. A second run prints:

```text
== 1. tables
...
customer: sample data skipped (customer.customers is already imported into ScalarDB)
inventory: sample data skipped (inventory.items is already imported into ScalarDB)
== 2. import into ScalarDB, coordinator
java.lang.IllegalArgumentException: DB-CORE-10052: The table already exists. Table: customer.customers
...
[main] WARN com.scalar.db.schemaloader.SchemaOperator - The coordinator tables already exist
setup-db OK. ...
```

`DB-CORE-10052` here only means that the table was imported before. The script imports one table at a
time, so that one already imported does not stop the others.

## Starting again: drop-db.sh

```sh
setup/drop-db.sh          # asks first; setup/drop-db.sh --yes does not ask
setup/setup-db.sh
```

`drop-db.sh` uses the same `setup/db.env`. **It drops the sample's tables with all their rows, and the
coordinator table**, and keeps the database. The Schema Loader needs each table's keys and columns to
drop it, so the script builds them from `scalardb.metadata`. It prints `drop-db OK`. A table that is not
in ScalarDB is skipped, so it can be run again.

A running ScalarDB Cluster keeps the tables' metadata in its cache. After `setup-db.sh` makes the
tables again, restart the Cluster. With Helm, restart the node's deployment, for example
`kubectl rollout restart deployment/scalardb-cluster-node` (the name depends on the Helm release).

## Checking the result

```sh
psql -h <host> -p <port> -U <user> -d db_pgfe_sample -c \
  "SELECT table_schema, table_name FROM information_schema.tables
   WHERE table_schema NOT IN ('pg_catalog', 'information_schema') ORDER BY 1, 2"
```

The tables: `coordinator.state`, `customer.customers`, `inventory.items`, `ordering.orders`,
`ordering.statements` and `scalardb.metadata`.

## Doing it by hand

These commands do the same as the script. Run them from the root of the repository. Download the
Schema Loader from the [ScalarDB v3.20.2](https://github.com/scalar-labs/scalardb/releases/tag/v3.20.2)
release page into `.tools/`.

```sh
# 1. the tables (and the same for inventory and ordering), and the sample data (customer and inventory)
psql -h <host> -p <port> -U <user> -d db_pgfe_sample -f schema/customer.sql
psql -h <host> -p <port> -U <user> -d db_pgfe_sample -f schema/seed/customer.sql

# 2. write the settings of step 2 above to schema-loader.properties (chmod 600, it holds the password)
echo '{}' > /tmp/empty.json
java -jar .tools/scalardb-schema-loader-3.20.2.jar --config schema-loader.properties \
  --schema-file schema/import.json --import
java -jar .tools/scalardb-schema-loader-3.20.2.jar --config schema-loader.properties \
  --schema-file /tmp/empty.json --coordinator
```

Notes on doing it by hand:

- `--import` with all of `schema/import.json` stops at the first table that is already imported. On a
  second run, import one table at a time, as the script does.
- Delete `schema-loader.properties` when you are done.

## Troubleshooting

- **`password authentication failed`:** step 1 fails at `psql`, before ScalarDB is used. Check
  `DB_USER` and `DB_PASSWORD` in `setup/db.env`.
- **`jq: command not found`:** install `jq`. Step 2 uses it to import one table at a time.
- **Collation:** the script does not check it. The PostgreSQL Frontend requires collation C, so check
  it before you go on:

  ```sh
  psql -h <host> -p <port> -U <user> -d db_pgfe_sample -c \
    "SELECT datname, datcollate FROM pg_database WHERE datname = 'db_pgfe_sample'"
  ```

  If it is not `C`, make the database again as in [README step 1](../README.md#1-create-the-database).
