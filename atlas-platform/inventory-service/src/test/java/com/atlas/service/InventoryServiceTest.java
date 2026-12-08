package com.atlas.service;

import com.atlas.common.events.InventoryReservationFailedEvent;
import com.atlas.common.events.InventoryReservedEvent;
import com.atlas.common.events.OrderCreatedEvent;
import com.atlas.common.events.OrderItemEvent;
import com.atlas.common.events.StockAlertEvent;
import com.atlas.common.exception.ResourceNotFoundException;
import com.atlas.kafka.InventoryEventProducer;
import com.atlas.model.InventoryModel;
import com.atlas.repository.InventoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.CacheManager;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private InventoryEventProducer eventProducer;
    @Mock
    private CacheManager cacheManager;

    @InjectMocks
    private InventoryService inventoryService;

    @Test
    void shouldThrowResourceNotFoundWhenProductMissing() {
        when(inventoryRepository.findByProductIdIgnoreCase("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> inventoryService.checkStock("MISSING"));
    }

    @Test
    void shouldReserveMultiItemOrderAndEmitStockAlert() {
        InventoryModel item1 = new InventoryModel("id-1", "SKU-1", 12, "WH-1", 10, 0L);
        InventoryModel item2 = new InventoryModel("id-2", "SKU-2", 25, "WH-1", 5, 0L);

        when(inventoryRepository.findByProductIdIgnoreCase("SKU-1")).thenReturn(Optional.of(item1));
        when(inventoryRepository.findByProductIdIgnoreCase("SKU-2")).thenReturn(Optional.of(item2));

        OrderCreatedEvent event = new OrderCreatedEvent(
                "ord-1",
                "user-1",
                List.of(new OrderItemEvent("SKU-1", 5), new OrderItemEvent("SKU-2", 3)),
                "PENDING");

        inventoryService.processOrder(event);

        assertEquals(7, item1.getQuantity());
        assertEquals(22, item2.getQuantity());
        verify(inventoryRepository).saveAll(anyList());
        verify(eventProducer).publishReserved(any(InventoryReservedEvent.class));
        verify(eventProducer).publishStockAlert(any(StockAlertEvent.class));
    }

    @Test
    void shouldFailOrderWithoutDeductingWhenAnyItemInsufficient() {
        InventoryModel item1 = new InventoryModel("id-1", "SKU-1", 10, "WH-1", 5, 0L);
        InventoryModel item2 = new InventoryModel("id-2", "SKU-2", 1, "WH-1", 5, 0L);

        when(inventoryRepository.findByProductIdIgnoreCase("SKU-1")).thenReturn(Optional.of(item1));
        when(inventoryRepository.findByProductIdIgnoreCase("SKU-2")).thenReturn(Optional.of(item2));

        OrderCreatedEvent event = new OrderCreatedEvent(
                "ord-2",
                "user-1",
                List.of(new OrderItemEvent("SKU-1", 2), new OrderItemEvent("SKU-2", 5)),
                "PENDING");

        inventoryService.processOrder(event);

        verify(inventoryRepository, never()).saveAll(anyList());
        verify(eventProducer).publishFailed(any(InventoryReservationFailedEvent.class));
    }

    @Test
    void shouldPublishFailureOnOptimisticLockConflict() {
        InventoryModel item1 = new InventoryModel("id-1", "SKU-1", 10, "WH-1", 5, 0L);
        when(inventoryRepository.findByProductIdIgnoreCase("SKU-1")).thenReturn(Optional.of(item1));
        when(inventoryRepository.saveAll(anyList())).thenThrow(new OptimisticLockingFailureException("conflict"));

        OrderCreatedEvent event = new OrderCreatedEvent(
                "ord-3",
                "user-1",
                List.of(new OrderItemEvent("SKU-1", 2)),
                "PENDING");

        inventoryService.processOrder(event);
        verify(eventProducer).publishFailed(any(InventoryReservationFailedEvent.class));
    }
}
