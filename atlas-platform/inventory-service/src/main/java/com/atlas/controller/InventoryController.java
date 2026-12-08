package com.atlas.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.atlas.dto.InventoryRequest;
import com.atlas.model.InventoryModel;
import com.atlas.service.InventoryService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @PostMapping
    public ResponseEntity<InventoryModel> addInventory(@Valid @RequestBody InventoryRequest request) {
        InventoryModel inventoryModel = inventoryService.addInventory(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryModel);
    }

    @GetMapping
    public ResponseEntity<List<InventoryModel>> getAllInventory() {
        return ResponseEntity.ok(inventoryService.getAllInventory());
    }

    @GetMapping("/{productId}")
    public ResponseEntity<InventoryModel> getInventoryById(@PathVariable String productId) {
        InventoryModel inventoryModel = inventoryService.checkStock(productId);
        return ResponseEntity.ok(inventoryModel);
    }

    @PutMapping("/{productId}")
    public ResponseEntity<InventoryModel> updateInventory(
            @PathVariable String productId,
            @Valid @RequestBody InventoryRequest request) {
        return ResponseEntity.ok(inventoryService.updateInventory(productId, request));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> deleteInventory(@PathVariable String productId) {
        inventoryService.deleteInventory(productId);
        return ResponseEntity.noContent().build();
    }
}
