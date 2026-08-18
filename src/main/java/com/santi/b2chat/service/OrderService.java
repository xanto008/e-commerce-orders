package com.santi.b2chat.service;

import com.santi.b2chat.dto.order.OrderItemRequest;
import com.santi.b2chat.dto.order.OrderItemResponse;
import com.santi.b2chat.dto.order.OrderRequest;
import com.santi.b2chat.dto.order.OrderResponse;
import com.santi.b2chat.dto.order.OrderStatusUpdateRequest;
import com.santi.b2chat.event.OrderCompletedEvent;
import com.santi.b2chat.event.OrderCreatedEvent;
import com.santi.b2chat.model.Order;
import com.santi.b2chat.model.OrderItem;
import com.santi.b2chat.model.OrderStatus;
import com.santi.b2chat.model.Product;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.OrderRepository;
import com.santi.b2chat.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductService productService;
    private final ApplicationEventPublisher eventPublisher;

    // Validacion sincrona previa (sin lock, best-effort): corre en el hilo
    // del request para poder responder 409 al toque en el caso comun.
    // No reemplaza la validacion atomica de create()/decreaseStock() — si
    // hay una carrera y el stock cambia justo despues de este chequeo, el
    // flujo async igual la detecta y avisa por OrderCreationFailedEvent.
    //
    // No valida que el usuario exista: el userId proviene de un JWT
    // valido, emitido unicamente para usuarios ya registrados -- esa
    // garantia la da la capa de autenticacion.
    @Transactional(readOnly = true)
    public void validateOrderRequest(OrderRequest request) {
        for (OrderItemRequest itemRequest : request.getItems()) {
            productService.assertStockAvailable(itemRequest.getProductId(), itemRequest.getQuantity());
        }
    }

    // @Async: todo el flujo (validar usuario, descontar stock, persistir)
    // corre en un hilo del pool de tareas, no en el hilo del request HTTP.
    // La transaccion arranca dentro de ese hilo nuevo, sin conflicto con el
    // EntityManager del hilo que atendio el POST.
    //
    // userId llega como parametro explicito, NO se lee de
    // CurrentUserContext aca adentro: es un ThreadLocal, y @Async corre en
    // OTRO hilo -- el controller ya lo leyo en el hilo correcto y lo pasa.
    @Async
    @Transactional
    public void create(Long userId, OrderRequest request) {
        // getReferenceById (no findById): no hace falta traer el usuario
        // completo, solo su id para la FK de la orden. Devuelve un proxy
        // sin ir a la BD todavia -- valido porque el userId viene de un
        // token firmado, emitido solo para usuarios que ya existian al
        // momento del login.
        User user = userRepository.getReferenceById(userId);

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);

        // Se ordena por productId para que, si dos órdenes compiten por los mismos
        // productos, ambas transacciones tomen los locks siempre en el mismo orden
        // y no se produzca un deadlock.
        List<OrderItemRequest> sortedItems = request.getItems().stream()
                .sorted(Comparator.comparing(OrderItemRequest::getProductId))
                .toList();

        for (OrderItemRequest itemRequest : sortedItems) {
            order.getItems().add(buildOrderItem(order, itemRequest));
        }

        Order saved = orderRepository.save(order);
        log.info("Orden creada: id={}, userId={}, items={}", saved.getId(), user.getId(), saved.getItems().size());

        eventPublisher.publishEvent(new OrderCreatedEvent(saved.getId()));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        Order order = findOrderById(id);
        return toOrderResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUser(Long userId) {
        return orderRepository.findByUserId(userId).stream()
                .map(this::toOrderResponse)
                .toList();
    }

    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatusUpdateRequest request) {
        Order order = findOrderById(id);
        order.setStatus(request.getStatus());
        // saveAndFlush (no solo save) para forzar el UPDATE ya mismo: @PreUpdate
        // recien corre en el flush, y necesitamos el updatedAt ya actualizado
        // para armar la respuesta.
        Order updated = orderRepository.saveAndFlush(order);
        log.info("Estado de orden actualizado: id={}, status={}", id, updated.getStatus());

        if (updated.getStatus() == OrderStatus.COMPLETED) {
            eventPublisher.publishEvent(new OrderCompletedEvent(updated.getId()));
        }

        return toOrderResponse(updated);
    }

    private OrderItem buildOrderItem(Order order, OrderItemRequest itemRequest) {
        Product product = productService.decreaseStock(itemRequest.getProductId(), itemRequest.getQuantity());

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setQuantity(itemRequest.getQuantity());
        item.setUnitPrice(product.getPrice());
        return item;
    }

    // Se asume que este id siempre existe: llega de un usuario autenticado
    // viendo su propia lista de pedidos (GET) o de un cambio de estado
    // interno (PUT status) -- no hay endpoint de borrado de ordenes en el
    // sistema, asi que un id ya emitido nunca desaparece.
    private Order findOrderById(Long id) {
        return orderRepository.findById(id).orElseThrow();
    }

    private OrderResponse toOrderResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getProduct().getId(),
                        item.getProduct().getName(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getSubtotal()))
                .toList();

        BigDecimal total = itemResponses.stream()
                .map(OrderItemResponse::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new OrderResponse(
                order.getId(),
                order.getUser().getId(),
                order.getStatus(),
                itemResponses,
                total,
                order.getCreatedAt(),
                order.getUpdatedAt());
    }
}
