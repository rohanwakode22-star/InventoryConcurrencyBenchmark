package com.example.inventory.service;

import com.example.inventory.model.Inventory;
import com.example.inventory.repository.InventoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
    private final InventoryRepository repository;

    public InventoryService(InventoryRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public boolean conditionalDecrement(long productId) {
        return repository.decrementIfAvailable(productId) == 1;
    }

    @Transactional
    public boolean pessimisticDecrement(long productId) {
        Inventory inventory = repository.findForUpdate(productId).orElse(null);
        if (inventory == null || inventory.getQuantity() <= 0) {
            return false;
        }
        inventory.setQuantity(inventory.getQuantity() - 1);
        return true;
    }
}
