package com.santi.b2chat.controller;

import com.santi.b2chat.dto.order.OrderAcceptedResponse;
import com.santi.b2chat.dto.order.OrderRequest;
import com.santi.b2chat.dto.order.OrderResponse;
import com.santi.b2chat.dto.order.OrderStatusUpdateRequest;
import com.santi.b2chat.exception.ForbiddenException;
import com.santi.b2chat.security.CurrentUserContext;
import com.santi.b2chat.service.OrderService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@Tag(name = "Orders")
@SecurityRequirement(name = "bearerAuth")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OrderAcceptedResponse create(@Valid @RequestBody OrderRequest request) {
        Long userId = CurrentUserContext.get();
        log.info("POST /orders - validando solicitud para userId={}", userId);
        orderService.validateOrderRequest(request);

        log.info("POST /orders - validaciones OK, creacion aceptada para userId={}", userId);
        orderService.create(userId, request);
        return new OrderAcceptedResponse(
                "El registro del pedido esta en progreso. Recibira una notificacion "
                        + "una vez se haya confirmado la creacion del pedido en el sistema.");
    }

    // Sin ownership que chequear a proposito: no hay ningun id en la ruta
    // que un cliente pueda falsear -- el "de quien son los pedidos" ya
    // esta resuelto por CurrentUserContext (el usuario del JWT).
    @GetMapping
    public List<OrderResponse> getOrdersByUser() {
        Long userId = CurrentUserContext.get();
        log.info("GET /orders - listando pedidos del usuario userId={}", userId);
        return orderService.getOrdersByUser(userId);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getById(@PathVariable Long id) {
        log.info("GET /orders/{} - buscando orden por id", id);
        OrderResponse response = orderService.getOrderById(id);

        if (!response.getUserId().equals(CurrentUserContext.get())) {
            throw new ForbiddenException("No podes consultar pedidos de otro usuario");
        }

        return ResponseEntity.ok(response);
    }

    // Sin chequeo de ownership a proposito: a diferencia del GET (un
    // usuario viendo SU propia lista), este endpoint modela un cambio de
    // estado disparado por otro actor del sistema (fulfillment, panel
    // interno), no necesariamente el usuario dueño del pedido.
    @PutMapping("/{id}/status")
    public ResponseEntity<OrderResponse> updateStatus(@PathVariable Long id,
                                                        @Valid @RequestBody OrderStatusUpdateRequest request) {
        log.info("PUT /orders/{}/status - actualizando estado a {}", id, request.getStatus());
        return ResponseEntity.ok(orderService.updateStatus(id, request));
    }
}
