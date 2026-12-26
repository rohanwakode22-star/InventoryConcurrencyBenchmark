package com.example.inventory.benchmark;

import com.example.inventory.controller.InventoryController;
import com.example.inventory.controller.InventoryController.DecrementResponse;
import com.example.inventory.model.Inventory;
import com.example.inventory.repository.InventoryRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class InventoryBenchmarkRunner implements ApplicationRunner {
    private static final long BASE_PRODUCT_ID = 42L;

    private final InventoryController controller;
    private final InventoryRepository repository;
    private final int requests;
    private final int concurrency;
    private final int initialQuantity;

    public InventoryBenchmarkRunner(
            InventoryController controller,
            InventoryRepository repository,
            org.springframework.core.env.Environment environment) {
        this.controller = controller;
        this.repository = repository;
        this.requests = environment.getProperty("benchmark.requests", Integer.class, 10000);
        this.concurrency = environment.getProperty("benchmark.concurrency", Integer.class, 10000);
        this.initialQuantity = environment.getProperty("benchmark.initial-quantity", Integer.class, 10000);
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (requests < 1 || concurrency < 1 || initialQuantity < requests) {
            throw new IllegalArgumentException("Use positive request/concurrency values and initial quantity >= requests");
        }

        System.out.printf("\nInventory benchmark: requests=%d, worker concurrency=%d, starting quantity=%d%n",
                requests, concurrency, initialQuantity);
        System.out.println("Times are controller method timings in-process; HTTP/network overhead is excluded.\n");

        runCase("LOW contention / conditional update", false, controller::conditionalDecrement);
        runCase("LOW contention / pessimistic lock", false, controller::pessimisticDecrement);
        runCase("HIGH contention / conditional update", true, controller::conditionalDecrement);
        runCase("HIGH contention / pessimistic lock", true, controller::pessimisticDecrement);
    }

    private void runCase(String label, boolean highContention, DecrementCall call) throws Exception {
        resetInventory();

        int workers = Math.min(concurrency, requests);
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Long> latenciesNanos = Collections.synchronizedList(new ArrayList<>(requests));
        AtomicInteger successes = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>(workers);

        for (int worker = 0; worker < workers; worker++) {
            final int workerId = worker;
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                for (int requestIndex = workerId; requestIndex < requests; requestIndex += workers) {
                    long productId = highContention ? BASE_PRODUCT_ID : BASE_PRODUCT_ID + workerId;
                    long requestStart = System.nanoTime();
                    ResponseEntity<DecrementResponse> response = call.invoke(productId);
                    long elapsed = System.nanoTime() - requestStart;
                    latenciesNanos.add(elapsed);
                    if (response.getBody() != null && response.getBody().successful()) {
                        successes.incrementAndGet();
                    }
                }
                return null;
            }));
        }

        ready.await();
        long wallStart = System.nanoTime();
        start.countDown();
        for (Future<?> future : futures) {
            future.get();
        }
        long wallElapsed = System.nanoTime() - wallStart;
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);

        double seconds = wallElapsed / 1_000_000_000.0;
        double throughput = requests / seconds;
        System.out.printf("%s%n", label);
        System.out.printf("  completed=%d/%d, throughput=%.1f requests/sec, avg=%.3f ms, p95=%.3f ms, p99=%.3f ms%n",
                successes.get(), requests, throughput,
                averageMs(latenciesNanos), percentileMs(latenciesNanos, 0.95),
                percentileMs(latenciesNanos, 0.99));
    }

    private void resetInventory() {
        List<Inventory> rows = new ArrayList<>();
        for (int worker = 0; worker < Math.min(concurrency, requests); worker++) {
            rows.add(new Inventory(BASE_PRODUCT_ID + worker, initialQuantity));
        }
        repository.saveAllAndFlush(rows);
    }

    private static double averageMs(List<Long> samples) {
        double total = 0;
        for (long sample : samples) {
            total += sample;
        }
        return total / samples.size() / 1_000_000.0;
    }

    private static double percentileMs(List<Long> samples, double percentile) {
        List<Long> sorted = new ArrayList<>(samples);
        Collections.sort(sorted);
        int index = Math.max(0, (int) Math.ceil(percentile * sorted.size()) - 1);
        return sorted.get(index) / 1_000_000.0;
    }

    @FunctionalInterface
    private interface DecrementCall {
        ResponseEntity<DecrementResponse> invoke(long productId);
    }
}
