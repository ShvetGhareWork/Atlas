package com.atlas;

import com.atlas.common.events.OrderCreatedEvent;
import com.atlas.common.exception.InsufficientStockException;
import com.atlas.dto.InventoryCheckResponse;
import com.atlas.dto.OrderLineItemsDto;
import com.atlas.dto.OrderRequest;
import com.atlas.dto.OrderResponse;
import com.atlas.kafka.OrderEventProducer;
import com.atlas.model.OrderLineItems;
import com.atlas.model.OrderModel;
import com.atlas.repository.OrderRepository;
import com.atlas.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderEventProducer orderEventProducer;

    @Mock
    private WebClient.Builder webClientBuilder;

    @InjectMocks
    private OrderService orderService;

    @SuppressWarnings("unchecked")
    private void mockInventoryStock(int availableQty) {
        WebClient webClient = mock(WebClient.class);
        WebClient.RequestHeadersUriSpec requestHeadersUriSpec = mock(WebClient.RequestHeadersUriSpec.class);
        WebClient.RequestHeadersSpec requestHeadersSpec = mock(WebClient.RequestHeadersSpec.class);
        WebClient.ResponseSpec responseSpec = mock(WebClient.ResponseSpec.class);

        when(webClientBuilder.build()).thenReturn(webClient);
        when(webClient.get()).thenReturn(requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri(anyString())).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.bodyToMono(InventoryCheckResponse.class))
                .thenReturn(Mono.just(new InventoryCheckResponse("SKU-1", availableQty, "WH-1")));
    }

    @Test
    void shouldPlaceMultiItemOrderSuccessfully() {
        OrderLineItemsDto item1 = new OrderLineItemsDto("PROD-1", "SKU-1", new BigDecimal("100.00"), 2);
        OrderLineItemsDto item2 = new OrderLineItemsDto("PROD-2", "SKU-2", new BigDecimal("50.00"), 3);
        OrderRequest request = new OrderRequest("USER-1", List.of(item1, item2));

        OrderModel savedOrder = new OrderModel(
                1L,
                "mock-order-id",
                "USER-1",
                List.of(
                        new OrderLineItems(1L, "SKU-1", new BigDecimal("100.00"), 2),
                        new OrderLineItems(2L, "SKU-2", new BigDecimal("50.00"), 3)
                ),
                "PENDING");

        mockInventoryStock(10);
        when(orderRepository.save(any(OrderModel.class))).thenReturn(savedOrder);

        OrderResponse result = orderService.placeOrder(request);

        assertNotNull(result.getOrderId());
        assertEquals("USER-1", result.getUserId());
        assertEquals("PENDING", result.getOrderStatus());
        assertEquals(2, result.getOrderLineItemsList().size());

        ArgumentCaptor<OrderCreatedEvent> eventCaptor = ArgumentCaptor.forClass(OrderCreatedEvent.class);
        verify(orderEventProducer, times(1)).publishOrderCreatedEvent(eventCaptor.capture());
        assertEquals(2, eventCaptor.getValue().getItems().size());
    }

    @Test
    void shouldThrowInsufficientStockWhenQuantityTooLow() {
        OrderLineItemsDto item1 = new OrderLineItemsDto("PROD-1", "SKU-1", new BigDecimal("100.00"), 5);
        OrderRequest request = new OrderRequest("USER-1", List.of(item1));

        mockInventoryStock(2);

        assertThrows(InsufficientStockException.class, () -> orderService.placeOrder(request));
    }

    @Test
    void shouldCancelPendingOrder() {
        OrderModel order = new OrderModel(1L, "ord-123", "USER-1", List.of(), "PENDING");
        when(orderRepository.findByOrderId("ord-123")).thenReturn(Optional.of(order));
        when(orderRepository.save(any(OrderModel.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = orderService.cancelOrder("ord-123");
        assertEquals("CANCELLED", response.getOrderStatus());
    }
}
