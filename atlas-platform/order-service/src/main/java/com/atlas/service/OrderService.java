package com.atlas.service;

import com.atlas.common.events.OrderCreatedEvent;
import com.atlas.common.events.OrderItemEvent;
import com.atlas.common.exception.InsufficientStockException;
import com.atlas.common.exception.ResourceNotFoundException;
import com.atlas.dto.InventoryCheckResponse;
import com.atlas.dto.OrderLineItemsDto;
import com.atlas.dto.OrderLineItemsResponse;
import com.atlas.dto.OrderRequest;
import com.atlas.dto.OrderResponse;
import com.atlas.kafka.OrderEventProducer;
import com.atlas.model.OrderLineItems;
import com.atlas.model.OrderModel;
import com.atlas.repository.OrderRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderEventProducer orderEventProducer;
    private final WebClient.Builder webClientBuilder;

    @CircuitBreaker(name = "inventory", fallbackMethod = "fallbackInventory")
    public OrderResponse placeOrder(OrderRequest request) {
        return placeOrder(request, null);
    }

    @CircuitBreaker(name = "inventory", fallbackMethod = "fallbackInventory")
    public OrderResponse placeOrder(OrderRequest request, String authenticatedUsername) {
        for (OrderLineItemsDto item : request.getOrderLineItemsDtoList()) {
            InventoryCheckResponse stock = webClientBuilder.build().get()
                    .uri("http://inventory-service/inventory/" + item.getSkuCode())
                    .retrieve()
                    .bodyToMono(InventoryCheckResponse.class)
                    .onErrorResume(WebClientResponseException.NotFound.class, ex -> Mono.empty())
                    .block();

            if (stock == null || stock.getQuantity() == null || stock.getQuantity() < item.getQuantity()) {
                throw new InsufficientStockException("Insufficient stock for SKU: " + item.getSkuCode());
            }
        }

        String resolvedUserId = (request.getUserId() != null && !request.getUserId().isBlank())
                ? request.getUserId()
                : authenticatedUsername;

        OrderModel order = new OrderModel();
        order.setOrderId(UUID.randomUUID().toString());
        order.setUserId(resolvedUserId);

        List<OrderLineItems> orderLineItems = request.getOrderLineItemsDtoList()
                .stream()
                .map(this::mapToEntity)
                .collect(Collectors.toList());

        order.setOrderLineItemsList(orderLineItems);
        order.setOrderStatus("PENDING");

        OrderModel savedOrder = orderRepository.save(order);
        log.info("Order saved to DB: {}", savedOrder.getOrderId());

        List<OrderItemEvent> itemEvents = orderLineItems.stream()
                .map(line -> new OrderItemEvent(line.getSkuCode(), line.getQuantity()))
                .collect(Collectors.toList());

        OrderCreatedEvent event = new OrderCreatedEvent(
                savedOrder.getOrderId(),
                savedOrder.getUserId(),
                itemEvents,
                savedOrder.getOrderStatus()
        );
        orderEventProducer.publishOrderCreatedEvent(event);

        return mapToResponse(savedOrder);
    }

    public OrderResponse fallbackInventory(OrderRequest request, Throwable throwable) {
        return fallbackInventory(request, null, throwable);
    }

    public OrderResponse fallbackInventory(OrderRequest request, String authenticatedUsername, Throwable throwable) {
        if (throwable instanceof InsufficientStockException ex) {
            throw ex;
        }
        log.error("Circuit Breaker Triggered for Inventory Service: {}", throwable.getMessage());
        OrderResponse response = new OrderResponse();
        response.setOrderStatus("SERVICE_UNAVAILABLE");
        return response;
    }

    @Transactional(readOnly = true)
    public Optional<OrderResponse> getOrderById(String orderId) {
        return orderRepository.findByOrderId(orderId)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(String userId) {
        List<OrderModel> orders = (userId != null && !userId.isBlank())
                ? orderRepository.findByUserId(userId)
                : orderRepository.findAll();
        return orders.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public OrderResponse cancelOrder(String orderId) {
        OrderModel order = orderRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if ("CONFIRMED".equalsIgnoreCase(order.getOrderStatus()) || "PENDING".equalsIgnoreCase(order.getOrderStatus())) {
            order.setOrderStatus("CANCELLED");
            order = orderRepository.save(order);
        }
        return mapToResponse(order);
    }

    private OrderLineItems mapToEntity(OrderLineItemsDto dto) {
        OrderLineItems entity = new OrderLineItems();
        entity.setPrice(dto.getPrice());
        entity.setQuantity(dto.getQuantity());
        entity.setSkuCode(dto.getSkuCode());
        return entity;
    }

    private OrderResponse mapToResponse(OrderModel model) {
        OrderResponse response = new OrderResponse();
        response.setOrderId(model.getOrderId());
        response.setUserId(model.getUserId());
        response.setOrderStatus(model.getOrderStatus());
        response.setOrderLineItemsList(model.getOrderLineItemsList()
                .stream()
                .map(this::mapToLineItemResponse)
                .collect(Collectors.toList()));
        return response;
    }

    private OrderLineItemsResponse mapToLineItemResponse(OrderLineItems entity) {
        OrderLineItemsResponse response = new OrderLineItemsResponse();
        response.setId(entity.getId());
        response.setSkuCode(entity.getSkuCode());
        response.setPrice(entity.getPrice());
        response.setQuantity(entity.getQuantity());
        return response;
    }
}
