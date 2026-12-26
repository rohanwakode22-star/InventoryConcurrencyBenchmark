# Inventory concurrency benchmark (Spring Boot + H2)

This standalone example compares two inventory decrement strategies through Spring controller methods:

- **Conditional update:** one `UPDATE ... WHERE quantity > 0` statement.
- **Pessimistic lock:** `SELECT ... FOR UPDATE`, then decrement in the same transaction.

At startup the app seeds product `42` (and extra product rows for the low-contention run) with quantity `10,000`. The benchmark submits 10,000 calls per case by default and prints successful calls, observed throughput, average latency, p95, and p99.

## Run

Requires Java 21 and Maven 3.9+.

```bash
cd /Users/rohanwakode/InventoryConcurrencyBenchmark
mvn spring-boot:run
```

The benchmark runs automatically on startup. The defaults submit 10,000 calls together for each case using Java virtual threads. The JDBC pool defaults to 64 connections, so all calls are launched concurrently while database access is bounded by the pool. Low contention assigns one product row per worker; high contention points every worker at product `42`. Adjust the workload with environment variables:

```bash
BENCH_REQUESTS=10000 BENCH_CONCURRENCY=10000 DB_POOL_SIZE=64 BENCH_INITIAL_QUANTITY=10000 mvn spring-boot:run
```

To keep the rows from running out, `BENCH_INITIAL_QUANTITY` must be at least `BENCH_REQUESTS`.

The app also exposes these endpoints for manual calls:

```text
POST http://localhost:8080/api/inventory/42/conditional-decrement
POST http://localhost:8080/api/inventory/42/pessimistic-decrement
```

H2 console: `http://localhost:8080/h2-console`, JDBC URL `jdbc:h2:mem:inventorybench`.

## Reading results

The benchmark calls the controller Java methods directly, so these timings include controller, service, transaction, and H2 work but exclude HTTP serialization and network overhead. All benchmark calls are launched through virtual threads; the JDBC pool bounds concurrent database connections. Throughput is measured from completion time, so 10,000 submitted calls do not imply 10,000 requests per second. This is useful for comparing the two code paths in a controlled demo, but H2 results do not predict Oracle performance. For an Oracle comparison, point the same app at an Oracle test schema and rerun with identical worker/request settings.
