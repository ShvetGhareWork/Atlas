package com.atlas.kafka;

import com.atlas.common.events.InventoryReservedEvent;
import com.atlas.common.events.OrderItemEvent;
import com.atlas.service.OptimizerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DemandEventConsumer {

    private final OptimizerService optimizerService;

    @KafkaListener(topics = "inventory-reserved", groupId = "ai-optimizer-group")
    public void handleInventoryReserved(InventoryReservedEvent event) {
        if (event.getItems() == null) {
            return;
        }
        for (OrderItemEvent item : event.getItems()) {
            optimizerService.recordDemand(item.getProductId(), item.getQuantity());
            log.debug("Recorded demand for productId={}, qty={}", item.getProductId(), item.getQuantity());
        }
    }
}
