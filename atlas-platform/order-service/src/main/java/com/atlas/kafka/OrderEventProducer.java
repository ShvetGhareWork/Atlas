package com.atlas.kafka;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.atlas.common.events.OrderCreatedEvent;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class OrderEventProducer {
    private static final String TOPIC = "order-created";

    @Autowired
    private KafkaTemplate<String, OrderCreatedEvent> kafkaTemplate;

    public void publishOrderCreatedEvent(OrderCreatedEvent event) {
        kafkaTemplate.send(TOPIC, event.getOrderId(), event)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        log.info("Order Created Event published successfully: {}", event.getOrderId());
                    } else {
                        log.error("Order Created Event failed to publish: {}", ex.getMessage());
                    }
                });
    }
}
