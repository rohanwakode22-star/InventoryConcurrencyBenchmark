package com.example.inventory.benchmark;

import com.example.inventory.model.Inventory;
import com.example.inventory.repository.InventoryRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class InventorySeeder implements ApplicationRunner {
    private final InventoryRepository repository;
    private final int concurrency;
    private final int requests;
    private final int initialQuantity;

    public InventorySeeder(InventoryRepository repository, Environment environment) {
        this.repository = repository;
        this.concurrency = environment.getProperty("benchmark.concurrency", Integer.class, 10000);
        this.requests = environment.getProperty("benchmark.requests", Integer.class, 10000);
        this.initialQuantity = environment.getProperty("benchmark.initial-quantity", Integer.class, 10000);
    }

    @Override
    public void run(ApplicationArguments args) {
        int productCount = Math.min(concurrency, requests);
        List<Inventory> inventory = new ArrayList<>(productCount);
        for (int worker = 0; worker < productCount; worker++) {
            inventory.add(new Inventory(42L + worker, initialQuantity));
        }
        repository.saveAllAndFlush(inventory);
    }
}
