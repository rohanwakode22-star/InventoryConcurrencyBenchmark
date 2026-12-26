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

## Recorded benchmark run

One run on the local Apple Silicon Mac used Java 25, Spring Boot 3.4.5, H2 2.3.232, 10,000 virtual-thread calls per case, and a 64-connection Hikari pool. All 10,000 calls succeeded in each case. Low contention used separate product IDs; high contention sent every call to product `42`.

| Contention | Strategy | Throughput (calls/sec) | Average (ms) | p95 (ms) | p99 (ms) |
| --- | --- | ---: | ---: | ---: | ---: |
| Low | Conditional update | 30,765.8 | 0.288 | 0.543 | 2.548 |
| Low | Pessimistic lock | 39,020.9 | 0.411 | 0.965 | 6.446 |
| High | Conditional update | 33,839.6 | 107.661 | 207.549 | 261.407 |
| High | Pessimistic lock | 16,218.1 | 295.502 | 488.113 | 535.549 |

Treat these as a single-run H2 baseline, not a stable performance conclusion or an Oracle prediction. The benchmark calls controller methods directly, so timings include controller, service, transaction, connection-pool wait, and H2 work, but exclude HTTP serialization and network overhead. The 10,000 calls are launched together; measured throughput is the achieved rate, not a configured 10,000 requests/second target. Repeat runs and use Oracle with the same settings for an Oracle comparison.
