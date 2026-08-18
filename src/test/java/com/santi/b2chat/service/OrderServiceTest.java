package com.santi.b2chat.service;

import com.santi.b2chat.dto.order.OrderItemRequest;
import com.santi.b2chat.dto.order.OrderRequest;
import com.santi.b2chat.dto.order.OrderResponse;
import com.santi.b2chat.dto.order.OrderStatusUpdateRequest;
import com.santi.b2chat.event.OrderCompletedEvent;
import com.santi.b2chat.event.OrderCreatedEvent;
import com.santi.b2chat.exception.InsufficientStockException;
import com.santi.b2chat.model.Order;
import com.santi.b2chat.model.OrderStatus;
import com.santi.b2chat.model.Product;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.OrderRepository;
import com.santi.b2chat.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductService productService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OrderService orderService;

    @Test
    void validateOrderRequest_shouldValidateStockForEachOrderItem() {
        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(10L, 2),
                new OrderItemRequest(20L, 1)));

        orderService.validateOrderRequest(request);

        verify(productService).assertStockAvailable(10L, 2);
        verify(productService).assertStockAvailable(20L, 1);
    }

    @Test
    void validateOrderRequest_shouldPropagateInsufficientStockException() {
        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(10L, 100)));
        Mockito.doThrow(new InsufficientStockException(10L, 100, 3))
                .when(productService).assertStockAvailable(10L, 100);

        assertThatThrownBy(() -> orderService.validateOrderRequest(request))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void create_shouldDecreaseStockOrderedByProductIdAndPublishOrderCreatedEvent() {
        // Items a proposito en desorden (20 antes que 10) para confirmar que
        // create() los reordena por productId antes de procesarlos.
        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(20L, 1),
                new OrderItemRequest(10L, 2)));

        User user = new User(1L, "santi@correo.com", "Santi", "Calle 123", null);
        Product product10 = new Product(10L, "Teclado", null, BigDecimal.valueOf(100), 5);
        Product product20 = new Product(20L, "Mouse", null, BigDecimal.valueOf(50), 5);

        when(userRepository.getReferenceById(1L)).thenReturn(user);
        when(productService.decreaseStock(10L, 2)).thenReturn(product10);
        when(productService.decreaseStock(20L, 1)).thenReturn(product20);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order order = inv.getArgument(0);
            order.setId(100L);
            return order;
        });

        orderService.create(1L, request);

        InOrder inOrder = Mockito.inOrder(productService);
        inOrder.verify(productService).decreaseStock(10L, 2);
        inOrder.verify(productService).decreaseStock(20L, 1);

        ArgumentCaptor<OrderCreatedEvent> captor = ArgumentCaptor.forClass(OrderCreatedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().orderId()).isEqualTo(100L);
    }

    @Test
    void getOrderById_shouldReturnOrderWhenExists() {
        Order order = sampleOrder();
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));

        OrderResponse response = orderService.getOrderById(100L);

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void getOrdersByUser_shouldReturnOnlyThatUsersOrders() {
        Order order = sampleOrder();
        when(orderRepository.findByUserId(1L)).thenReturn(List.of(order));

        List<OrderResponse> response = orderService.getOrdersByUser(1L);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getId()).isEqualTo(100L);
    }

    @Test
    void updateStatus_shouldNotPublishOrderCompletedEventWhenNewStatusIsNotCompleted() {
        Order order = sampleOrder();
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.updateStatus(100L, new OrderStatusUpdateRequest(OrderStatus.PROCESSING));

        verify(eventPublisher, never()).publishEvent(any(OrderCompletedEvent.class));
    }

    @Test
    void updateStatus_shouldPublishOrderCompletedEventWhenNewStatusIsCompleted() {
        Order order = sampleOrder();
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.updateStatus(100L, new OrderStatusUpdateRequest(OrderStatus.COMPLETED));

        ArgumentCaptor<OrderCompletedEvent> captor = ArgumentCaptor.forClass(OrderCompletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().orderId()).isEqualTo(100L);
    }

    private Order sampleOrder() {
        Order order = new Order();
        order.setId(100L);
        order.setUser(new User(1L, "santi@correo.com", "Santi", "Calle 123", null));
        order.setStatus(OrderStatus.PENDING);
        return order;
    }
}
