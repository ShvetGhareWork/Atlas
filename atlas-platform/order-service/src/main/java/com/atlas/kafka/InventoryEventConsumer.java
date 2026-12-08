package com.atlas.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.atlas.common.events.InventoryReservationFailedEvent;
import com.atlas.common.events.InventoryReservedEvent;
import com.atlas.repository.OrderRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryEventConsumer {

    private final OrderRepository orderRepository;

    @KafkaListener(topics = "inventory-reserved", groupId = "order-service-group")
    public void handleInventoryReserved(InventoryReservedEvent event) {
        log.info("Inventory reserved for orderId={}", event.getOrderId());
        orderRepository.findByOrderId(event.getOrderId()).ifPresent(order -> {
            order.setOrderStatus("CONFIRMED");
            orderRepository.save(order);
            log.info("Order {} status updated to CONFIRMED", event.getOrderId());
        });
    }

    @KafkaListener(topics = "inventory-reservation-failed", groupId = "order-service-group")
    public void handleInventoryFailure(InventoryReservationFailedEvent event) {
        log.error("Received Inventory Failure for Order {}: {}", event.getOrderId(), event.getReason());
        orderRepository.findByOrderId(event.getOrderId()).ifPresent(order -> {
            order.setOrderStatus("FAILED");
            orderRepository.save(order);
            log.info("Order {} status updated to FAILED", event.getOrderId());
        });
    }
}
