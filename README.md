# demo-pgfe-sample

A Spring Boot sample that runs ScalarDB transactions from SQL through the **PostgreSQL Frontend
(PGFE) of ScalarDB Cluster**. The application uses PostgreSQL's JDBC driver and plain SQL
(`JdbcTemplate`); ScalarDB Cluster runs each transaction as one ScalarDB transaction (Consensus
Commit) over all the storages it touches.

The data is in three namespaces. Each namespace is a schema in one PostgreSQL database, and each is
registered in ScalarDB Cluster as a storage of its own (multi-storage):

| Namespace (schema) | Storage | Tables |
|---|---|---|
| `customer` | `customer` | `customer.customers` |
| `inventory` | `inventory` | `inventory.items` |
| `ordering` | `ordering` | `ordering.orders`, `ordering.statements` (and ScalarDB's coordinator table, in the namespace `coordinator`) |

The three storages point at the same database here. They could as well be three databases or three
servers: only the Cluster's storage settings would change, not the application.

| Operation | Namespaces |
|---|---|
| CRUD of each table (`/customer-customers`, `/inventory-items`, `/ordering-orders`, `/ordering-statements`) | one |
| Add stock, for a delivery (`POST /inventory-items/{id}/add-stock?qty=`) | `inventory` |
| Place an order (`POST /orders`): reduce stock, charge the customer, write the order and its lines | all three |
| Cancel an order (`POST /orders/{id}/cancel`), read orders (`GET /orders/{id}`, `GET /customers/{id}/orders`) | all three |

Every operation is one transaction through the PostgreSQL Frontend, whether it touches one namespace
or three.

```mermaid
flowchart LR
  app["Spring Boot (this sample)<br/>PostgreSQL JDBC driver"]
  cluster["ScalarDB Cluster<br/>PostgreSQL Frontend"]
  subgraph db["PostgreSQL: db_pgfe_sample"]
    c["schema customer"]
    i["schema inventory"]
    o["schema ordering"]
  end
  app -- "jdbc:postgresql://cluster:5439/..." --> cluster
  cluster -- "storage customer" --> c
  cluster -- "storage inventory" --> i
  cluster -- "storage ordering" --> o
```

## How the code is written

- **One DataSource, made by Spring Boot.** `spring.datasource.*` in `application.properties` and
  `application-local.properties`: the PostgreSQL Frontend's URL (`jdbc:postgresql://<cluster>:5439/…`)
  and PostgreSQL's JDBC driver. Spring Boot also makes the `JdbcTemplate` and the transaction manager
  (a `JdbcTransactionManager`). The sample has no DataSource configuration of its own.
- **Repositories** (`repository/`) are `@Repository` classes with a `JdbcTemplate`, and plain
  PostgreSQL SQL. They run in the caller's transaction.
- **Services** (`service/`) are `@Transactional` (one method = one transaction) and `@Retryable`
  (Spring Framework 7, `retry.*` in `application.properties`): a method that fails with one of Spring's
  transient failures, such as a conflict (SQLSTATE 40001), runs again as a new transaction.
  - ScalarDB finds conflicts between transactions and reports them as 40001, often at `COMMIT`.
    `JdbcTransactionManager` turns a refused commit into the same kind of exception, so it is retried
    too.
  - **PGFE reports a commit whose outcome is unknown as SQLSTATE 40003.** Its class, 40 (transaction
    rollback), is the same as a conflict's, so Spring treats it as transient and the method is retried,
    although the first attempt may have committed (for example, an order placed twice). This has been
    reported for PGFE. The sample does not work around it.
- **Reads are plain `SELECT`s, without `FOR UPDATE`.** The PostgreSQL Frontend does not lock rows on a
  read. A row that two transactions read and both write back (an item's stock, a customer's credit)
  makes one of them fail with 40001; it is retried and reads the row again. No update is lost.
- `controller/ApiExceptionHandler.java` (`@RestControllerAdvice`) turns the exceptions into the error
  codes below. A failure that may have committed (SQLSTATE 40003, or a lost connection) is 9200: check
  the outcome before sending the request again.
- Everything runs in READ COMMITTED, the isolation level of ScalarDB's transactions in the Cluster
  (step 3 C). The PostgreSQL Frontend runs every transaction at the Cluster's level, whatever level the
  connection asks for.

## What you need

- JDK 25 (the Gradle toolchain), `psql`, `curl` and `jq`
- One PostgreSQL database, created with collation C (the PostgreSQL Frontend requires it)
- **ScalarDB Cluster** 3.20 with the PostgreSQL Frontend on (`scalar.db.postgres.enabled=true`) and
  its license. Setting up the Cluster is not part of this sample. You add the storages to it in step 3.
- Enough connections on the database server. The Cluster settings of step 3 make the Cluster's
  connection pools small: at most 54 connections per Cluster node for the three storages, within
  PostgreSQL's default `max_connections` (100). With ScalarDB's default pools, the Cluster can use up
  to 250 connections per storage. If you make the pools larger or run more Cluster nodes, raise
  `max_connections` to match. The application connects to the Cluster, not to the database.

## 1. Create the database

On the PostgreSQL server, as a superuser:

```sql
CREATE DATABASE db_pgfe_sample OWNER <user> LC_COLLATE 'C' LC_CTYPE 'C' TEMPLATE template0;
```

## 2. Make the tables and import them into ScalarDB

Copy the settings file:

```sh
cp setup/db.env.example setup/db.env && chmod 600 setup/db.env
```

Open `setup/db.env` in an editor and replace every `<...>` with your values. Leave none of them in
the file: the shell reads `<host>` as a redirection, and `setup-db.sh` then stops with
`syntax error near unexpected token 'newline'`.

```sh
vi setup/db.env
```

For example (the host, user and password are examples):

```sh
export DB_HOST=db.example.com
export DB_PORT=5432
export DB_NAME=db_pgfe_sample
export DB_USER=app_owner
export DB_PASSWORD='change-me'
```

Then make the tables:

```sh
setup/setup-db.sh
```

`setup-db.sh` makes the three schemas and their tables (`schema/<namespace>.sql`), puts in some
sample data, and imports the tables into ScalarDB with the Schema Loader. It ends with `setup-db OK`.
**It connects only to the database. ScalarDB Cluster is not needed for this step.** You can run it
again at any time.

The sample data: customers 1 to 3 (`alice`, `bob`, `carol`) and items 1 to 5 (`pen`, `notebook`,
`eraser`, `ruler`, `stapler`), with no orders. It goes in only the first time, before the tables are
imported. `SEED=0 setup/setup-db.sh` leaves it out.

To start again from empty tables, run `setup/drop-db.sh`. It drops the tables and their rows, and the
database is kept. Then run `setup-db.sh` again, and restart ScalarDB Cluster, which keeps the old
tables' metadata in its cache.

What each step does, the settings, the output and how to do it by hand: [setup/README.md](setup/README.md).

After this, write to these tables only through ScalarDB (the PostgreSQL Frontend). Plain `psql` would
bypass ScalarDB's transactions, so use it only to read.

## 3. Add the storages to ScalarDB Cluster, and restart it

The Cluster has to know where the namespaces are. This takes two additions to the Cluster node's
properties:

- **storages:** three storages of ScalarDB's multi-storage, all on the sample's database.
- **namespaces:** each namespace mapped to its storage.

For this sample, each storage also needs cross-partition scans, and the example makes its connection
pools small (A below). The Cluster's isolation level is READ COMMITTED (C). All the lines are in
[`cluster/multi-storage.properties.example`](cluster/multi-storage.properties.example), in the order
of A to C below. Copy them into the Cluster's settings, and replace every `<...>` with your values: the
database host as the Cluster node reaches it, and the user.

### Where to put the lines

With Helm, in `scalardbCluster.scalardbClusterNodeProperties` in the custom values:

```yaml
scalardbCluster:
  scalardbClusterNodeProperties: |
    # ... the lines that are already there (the license, scalar.db.postgres.enabled=true, ...)
    # A. Storages
    scalar.db.storage=multi-storage
    scalar.db.multi_storage.storages=customer,inventory,ordering
    # ... for each storage: its connection, scans, connection pools
    # B. Namespaces
    scalar.db.multi_storage.namespace_mapping=...
    # C. Isolation level
    scalar.db.consensus_commit.isolation_level=...
  # the Secret with the database's password
  secretName: scalardb-credentials-secret
```

Without Helm, put the same lines in the node's `scalardb-cluster-node.properties`.

If the Cluster already has lines such as `scalar.db.storage` or `scalar.db.transaction_manager`, replace
them instead of writing them twice. How to add the storages depends on the Cluster's current settings:

- **If the Cluster already uses multi-storage:**
  - add `customer,inventory,ordering` to its `scalar.db.multi_storage.storages`;
  - add the three mappings (not `coordinator`) to its `namespace_mapping`;
  - keep its own `default_storage` and its coordinator.
- **If the Cluster uses one storage (`scalar.db.storage=jdbc`):**
  - switch it to multi-storage;
  - keep the existing database as one more storage;
  - map its namespaces and the coordinator to it, and make it the `default_storage`.

### A. Storages

List the three storages, then set each of them. These are the lines for `customer`:

```properties
scalar.db.storage=multi-storage
scalar.db.multi_storage.storages=customer,inventory,ordering

# the connection
scalar.db.multi_storage.storages.customer.storage=jdbc
scalar.db.multi_storage.storages.customer.contact_points=jdbc:postgresql://<db-host>:5432/db_pgfe_sample
scalar.db.multi_storage.storages.customer.username=<user>
scalar.db.multi_storage.storages.customer.password=${env:DB_PASSWORD}
# cross-partition scans
scalar.db.multi_storage.storages.customer.cross_partition_scan.enabled=true
scalar.db.multi_storage.storages.customer.cross_partition_scan.filtering.enabled=true
scalar.db.multi_storage.storages.customer.cross_partition_scan.ordering.enabled=true
# connection pools
scalar.db.multi_storage.storages.customer.jdbc.connection_pool.min_idle=4
scalar.db.multi_storage.storages.customer.jdbc.connection_pool.max_total=12
scalar.db.multi_storage.storages.customer.jdbc.table_metadata.connection_pool.min_idle=1
scalar.db.multi_storage.storages.customer.jdbc.table_metadata.connection_pool.max_total=3
scalar.db.multi_storage.storages.customer.jdbc.admin.connection_pool.min_idle=1
scalar.db.multi_storage.storages.customer.jdbc.admin.connection_pool.max_total=3

# ... the same lines for inventory and ordering (the same contact_points)
```

- **Connection:** the three storages have the same `contact_points`: the sample's database. Each
  namespace is the schema of the same name. `${env:DB_PASSWORD}` reads an environment variable of the
  Cluster node. With Helm, put the password in a Kubernetes Secret with the key `DB_PASSWORD`, and name
  the Secret in `scalardbCluster.secretName`. The chart passes each key of the Secret to the node as an
  environment variable.
- **Cross-partition scans:** the sample reads orders by customer and order lines by order. These reads
  do not give the whole primary key. Without these lines, they fail with
  `DB-CORE-10008: Cross-partition scan filtering is not enabled`.
- **Connection pools:** they keep the Cluster within PostgreSQL's default connection limit: at most 18
  connections for each storage, 54 for the three. See "What you need".

### B. Namespaces

```properties
scalar.db.multi_storage.namespace_mapping=customer:customer,inventory:inventory,ordering:ordering,coordinator:ordering
scalar.db.multi_storage.default_storage=ordering
```

Each pair is `<namespace>:<storage>`, with the storage names of A. `coordinator:ordering` maps the
`coordinator` namespace to the storage `ordering`, so ScalarDB's coordinator table is made through
that storage (the schema `coordinator` in the same database). Step 2 made it with the same mapping.

### C. Isolation level

```properties
scalar.db.transaction_manager=consensus-commit
scalar.db.consensus_commit.isolation_level=READ_COMMITTED
```

This is the isolation level of ScalarDB's transactions, the level this sample is written for. It
applies to the whole Cluster, so it applies to other applications on the same Cluster too.

### Restart

A running Cluster does not pick up new storages, so the restart is needed.

- **With Helm:** run `helm upgrade` with the changed custom values. The chart replaces the pods when the
  node's properties change. The release, file and Deployment names and the chart version are examples
  (`helm list` shows yours):

  ```sh
  helm upgrade scalardb-cluster scalar-labs/scalardb-cluster \
    -f scalardb-cluster-custom-values.yaml --version 1.14.0
  kubectl rollout status deployment/scalardb-cluster-node
  ```

  When nothing changes in the custom values, the pods stay as they are. Restart them with
  `kubectl rollout restart deployment/scalardb-cluster-node`:

  - after you change only the Secret: the node reads it when it starts;
  - after you make the tables again (`setup/drop-db.sh`, then `setup/setup-db.sh`): the Cluster keeps the
    old tables' metadata in its cache.
- **Without Helm:** restart the node.

### Check

After the restart, connect to the PostgreSQL Frontend and read one table in each namespace:

```sh
psql -h <cluster-host> -p 5439 -U <user> -d ordering -c "SELECT count(*) FROM customer.customers"
psql -h <cluster-host> -p 5439 -U <user> -d ordering -c "SELECT count(*) FROM inventory.items"
psql -h <cluster-host> -p 5439 -U <user> -d ordering -c "SELECT count(*) FROM ordering.orders"
```

Each prints a count (3, 5 and 0 with the sample data). The user and password are those of the
Cluster: any, if the Cluster has no authentication.

## 4. Run the sample

Copy the settings file:

```sh
cp src/main/resources/application-local.properties.example src/main/resources/application-local.properties
chmod 600 src/main/resources/application-local.properties
```

Open it in an editor and replace every `<...>`: the PostgreSQL Frontend's URL, user and password
(those of the Cluster).

```sh
vi src/main/resources/application-local.properties
```

For example (the host, user and password are examples; the Cluster has no authentication):

```properties
spring.datasource.url=jdbc:postgresql://cluster.example.com:5439/ordering
spring.datasource.username=app
spring.datasource.password=app
```

Then start the sample:

```sh
./gradlew bootRun
```

At start-up, the sample connects once and logs what it reached. The API listens on port 8080;
Swagger UI is at `http://localhost:8080/swagger-ui.html`.

If it cannot connect, the sample stops at start-up. For example, `Connection to <cluster-host>:5439
refused` means that the PostgreSQL Frontend cannot be reached. Check that the Cluster runs and that
its port 5439 is exposed: on minikube, `minikube tunnel` must keep running. Then run the psql lines of
[Check](#check) again.

```sh
B=http://localhost:8080
# one namespace
curl -s $B/customer-customers/1          # alice, from the sample data
curl -s $B/inventory-items/1             # pen
curl -s -X POST "$B/inventory-items/1/add-stock?qty=5"
# across the namespaces
curl -s -X POST $B/orders -H 'Content-Type: application/json' \
  -d '{"customer_id":1,"items":[{"item_id":1,"qty":3}]}'
curl -s $B/customers/1/orders
curl -s -X POST $B/orders/<order_id>/cancel
```

`local/try.sh [base-url]` runs a set of these calls and checks the results. It then sends add-stock
and orders for the same item at the same time and checks that the stock and the credit add up. It
ends with `try OK`.

Errors:

| Code | Meaning | HTTP status |
|---|---|---|
| 9100 | condition not met | 400 |
| 9200 | the transaction may have been committed (commit outcome unknown, or a lost connection) | 500 |
| 9300 | database or transaction failure, after the retries | 500 |
| 9400 | bad request | 400 |
| 9700 | not found | 404 |
| 9800 | credit limit exceeded | 409 |
| 9801 | out of stock | 409 |
| 9802 | order not cancellable | 409 |

## Notes

- With many requests on one row at the same time, some fail with 9300 after `retry.max-retries`
  (2 retries). Raise `retry.max-retries` if that happens too often.
- `FOR UPDATE` is accepted by the PostgreSQL Frontend but, in READ COMMITTED, does not lock the row
  (no error or warning). The sample does not use it: conflicts on written rows are found when the
  transactions commit.
- Tested with the PostgreSQL Frontend 3.20.2 (standalone), the Schema Loader 3.20.2 and PostgreSQL 16.
