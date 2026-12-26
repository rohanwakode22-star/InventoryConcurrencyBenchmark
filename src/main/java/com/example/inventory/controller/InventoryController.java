package com.example.inventory.controller;

import com.example.inventory.service.InventoryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {
    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @PostMapping("/{productId}/conditional-decrement")
    public ResponseEntity<DecrementResponse> conditionalDecrement(@PathVariable long productId) {
        return response(service.conditionalDecrement(productId));
    }

    @PostMapping("/{productId}/pessimistic-decrement")
    public ResponseEntity<DecrementResponse> pessimisticDecrement(@PathVariable long productId) {
        return response(service.pessimisticDecrement(productId));
    }

    private ResponseEntity<DecrementResponse> response(boolean successful) {
        DecrementResponse body = new DecrementResponse(successful,
                successful ? "decremented" : "out of stock or product not found");
        return ResponseEntity.status(successful ? HttpStatus.OK : HttpStatus.CONFLICT).body(body);
    }

    public record DecrementResponse(boolean successful, String message) {
    }
}
