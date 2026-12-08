package com.atlas.kafka;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.atlas.common.events.InventoryReservationFailedEvent;
import com.atlas.common.events.InventoryReservedEvent;
import com.atlas.common.events.StockAlertEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishReserved(InventoryReservedEvent event) {
        kafkaTemplate.send("inventory-reserved", event.getOrderId(), event);
        log.info("Inventory reserved event published: {}", event.getOrderId());
    }

    public void publishFailed(InventoryReservationFailedEvent event) {
        kafkaTemplate.send("inventory-reservation-failed", event.getOrderId(), event);
        log.info("Inventory reservation failed event published: {}", event.getOrderId());
    }

    public void publishStockAlert(StockAlertEvent event) {
        kafkaTemplate.send("stock-alert", event.getProductId(), event);
        log.warn("Low stock alert published for productId={}, remaining={}",
                event.getProductId(), event.getCurrentQuantity());
    }
}
