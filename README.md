# demo-pgfe-sample

A Spring Boot sample that runs ScalarDB transactions from SQL through the **PostgreSQL Frontend
(PGFE) of ScalarDB Cluster**. The application uses PostgreSQL's JDBC driver and plain SQL
(`JdbcTemplate`); ScalarDB Cluster runs each transaction as one ScalarDB transaction (Consensus
Commit).

Everything is done through the PostgreSQL Frontend with `psql` and the application: the tables are
made with SQL through the Frontend, and nothing is added to the Cluster's settings.

The data is in three ScalarDB namespaces. In the PostgreSQL Frontend, a schema is a namespace:

| Namespace (schema) | Tables |
|---|---|
| `customer` | `customer.customers` |
| `inventory` | `inventory.items` |
| `ordering` | `ordering.orders`, `ordering.statements` |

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
  psql["psql<br/>schema/*.sql"]
  app["Spring Boot (this sample)<br/>PostgreSQL JDBC driver"]
  cluster["ScalarDB Cluster<br/>PostgreSQL Frontend :5439"]
  db[("the Cluster's storage")]
  psql --> cluster
  app -- "jdbc:postgresql://cluster:5439/..." --> cluster
  cluster --> db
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
- The PostgreSQL Frontend runs every transaction at the Cluster's isolation level
  (`scalar.db.consensus_commit.isolation_level`), whatever level the connection asks for. The sample is
  written for READ COMMITTED and also runs at ScalarDB's default, SNAPSHOT.

## What you need

- **ScalarDB Cluster** 3.20 with the PostgreSQL Frontend on (`scalar.db.postgres.enabled=true`, port
  5439 by default), reachable from where you run `psql` and the sample. Setting up the Cluster is not
  part of this sample. The sample uses the Cluster's storage as it is.
- A user of the Cluster that may create schemas and tables (any user, if the Cluster has no
  authentication).
- `psql`, JDK 25 (the Gradle toolchain), `curl` and `jq`

## 1. Make the tables

Make the three namespaces with their tables and indexes, and ScalarDB's coordinator tables, through
the PostgreSQL Frontend:

```sh
psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/create.sql
```

Then put in the sample data: customers 1 to 3 (`alice`, `bob`, `carol`) and items 1 to 5 (`pen`,
`notebook`, `eraser`, `ruler`, `stapler`), with no orders.

```sh
psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/seed.sql
```

- The database name in `-d` does not matter here: in the PostgreSQL Frontend it names the default
  namespace for table names without one, and the SQL files name every table with its namespace.
- [`schema/create.sql`](schema/create.sql): `CREATE SCHEMA` makes a namespace and `CREATE TABLE` a
  ScalarDB table. The first column of the primary key becomes the table's partition key and the others
  its clustering key (`ordering.statements`: partition key `order_id`, clustering key `line_no`). Each
  index covers one column. `CREATE COORDINATOR TABLES` makes ScalarDB's coordinator tables, or does
  nothing if they exist.
- `create.sql` is for one run: `CREATE INDEX` fails with `DB-CORE-10055: The index already exists` if
  the tables were made before. To start again, see [Start again](#start-again).
- `seed.sql` can be run again: rows that exist are kept.

Check the tables:

```sh
psql -h <cluster-host> -p 5439 -U <user> -d postgres -c "SELECT count(*) FROM customer.customers"   # 3
psql -h <cluster-host> -p 5439 -U <user> -d postgres -c "SELECT count(*) FROM inventory.items"      # 5
psql -h <cluster-host> -p 5439 -U <user> -d postgres -c "SELECT count(*) FROM ordering.orders"      # 0
```

The user and password are those of the Cluster: any, if the Cluster has no authentication.

## 2. Run the sample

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
its port 5439 is exposed: on minikube, `minikube tunnel` must keep running.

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

## Start again

Drop the tables, with all their rows, and the three namespaces, then make them again:

```sh
psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/drop.sql
psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/create.sql
psql -h <cluster-host> -p 5439 -U <user> -d postgres -v ON_ERROR_STOP=1 -f schema/seed.sql
```

`drop.sql` keeps ScalarDB's coordinator tables, which other applications on the same Cluster use.
The PostgreSQL Frontend notes that table metadata is cached for 60 seconds; if a statement right after
making the tables again reports a missing or old table, wait a minute and run it again.

## Notes

- After step 1, write to these tables only through ScalarDB (the PostgreSQL Frontend). A direct
  connection to the database would bypass ScalarDB's transactions.
- With many requests on one row at the same time, some fail with 9300 after `retry.max-retries`
  (2 retries). Raise `retry.max-retries` if that happens too often.
- `FOR UPDATE` is accepted by the PostgreSQL Frontend but does not lock the row (no error or warning).
  The sample does not use it: conflicts on written rows are found when the transactions commit.
- Tested with the PostgreSQL Frontend 3.20.2 (standalone, one JDBC storage on PostgreSQL 16, no other
  settings).
