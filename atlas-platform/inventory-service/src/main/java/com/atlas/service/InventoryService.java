package com.atlas.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.atlas.common.events.InventoryReservationFailedEvent;
import com.atlas.common.events.InventoryReservedEvent;
import com.atlas.common.events.OrderCreatedEvent;
import com.atlas.common.events.OrderItemEvent;
import com.atlas.common.events.StockAlertEvent;
import com.atlas.common.exception.ResourceNotFoundException;
import com.atlas.dto.InventoryRequest;
import com.atlas.kafka.InventoryEventProducer;
import com.atlas.model.InventoryModel;
import com.atlas.repository.InventoryRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryEventProducer eventProducer;
    private final CacheManager cacheManager;

    @CachePut(value = "inventory", key = "#result.productId")
    @Transactional
    public InventoryModel addInventory(InventoryRequest request) {
        InventoryModel model = inventoryRepository.findByProductIdIgnoreCase(request.getProductId().trim())
                .orElseGet(InventoryModel::new);
        model.setProductId(request.getProductId().trim());
        model.setQuantity(request.getQuantity());
        if (request.getWarehouseId() != null && !request.getWarehouseId().isBlank()) {
            model.setWarehouseId(request.getWarehouseId());
        }
        if (request.getReorderThreshold() != null) {
            model.setReorderThreshold(request.getReorderThreshold());
        }
        return inventoryRepository.save(model);
    }

    @Transactional(readOnly = true)
    public List<InventoryModel> getAllInventory() {
        return inventoryRepository.findAll();
    }

    @Cacheable(value = "inventory", key = "#productId")
    @Transactional(readOnly = true)
    public InventoryModel checkStock(String productId) {
        log.info("Checking stock for productId: [{}]", productId);
        return inventoryRepository.findByProductIdIgnoreCase(productId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    @CachePut(value = "inventory", key = "#productId")
    @Transactional
    public InventoryModel updateInventory(String productId, InventoryRequest request) {
        InventoryModel existing = inventoryRepository.findByProductIdIgnoreCase(productId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        existing.setQuantity(request.getQuantity());
        if (request.getWarehouseId() != null && !request.getWarehouseId().isBlank()) {
            existing.setWarehouseId(request.getWarehouseId());
        }
        if (request.getReorderThreshold() != null) {
            existing.setReorderThreshold(request.getReorderThreshold());
        }
        return inventoryRepository.save(existing);
    }

    @CacheEvict(value = "inventory", key = "#productId")
    @Transactional
    public void deleteInventory(String productId) {
        InventoryModel existing = inventoryRepository.findByProductIdIgnoreCase(productId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        inventoryRepository.delete(existing);
    }

    @Transactional
    public void processOrder(OrderCreatedEvent event) {
        List<OrderItemEvent> items = event.getItems();
        if (items == null || items.isEmpty()) {
            eventProducer.publishFailed(new InventoryReservationFailedEvent(
                    event.getOrderId(), null, "Order contains no items"));
            return;
        }

        try {
            List<InventoryModel> modelsToUpdate = new ArrayList<>();
            for (OrderItemEvent item : items) {
                Optional<InventoryModel> optional = inventoryRepository.findByProductIdIgnoreCase(item.getProductId());
                if (optional.isEmpty() || optional.get().getQuantity() < item.getQuantity()) {
                    eventProducer.publishFailed(new InventoryReservationFailedEvent(
                            event.getOrderId(),
                            item.getProductId(),
                            "Insufficient stock for product: " + item.getProductId()));
                    return;
                }
                InventoryModel inventory = optional.get();
                inventory.setQuantity(inventory.getQuantity() - item.getQuantity());
                modelsToUpdate.add(inventory);
            }

            inventoryRepository.saveAll(modelsToUpdate);

            Cache cache = cacheManager != null ? cacheManager.getCache("inventory") : null;
            for (InventoryModel updated : modelsToUpdate) {
                if (cache != null) {
                    cache.evict(updated.getProductId());
                }
                int threshold = updated.getReorderThreshold() != null ? updated.getReorderThreshold() : 10;
                if (updated.getQuantity() <= threshold) {
                    eventProducer.publishStockAlert(new StockAlertEvent(
                            updated.getProductId(),
                            updated.getQuantity(),
                            threshold,
                            "Low stock alert for " + updated.getProductId()));
                }
            }

            eventProducer.publishReserved(new InventoryReservedEvent(
                    event.getOrderId(),
                    event.getUserId(),
                    items,
                    "RESERVED"));
            log.info("Inventory reserved for orderId={}", event.getOrderId());
        } catch (OptimisticLockingFailureException e) {
            log.warn("Concurrent update detected for orderId={}, publishing failure", event.getOrderId());
            eventProducer.publishFailed(new InventoryReservationFailedEvent(
                    event.getOrderId(),
                    items.get(0).getProductId(),
                    "Concurrent update conflict, please retry"));
        }
    }
}
