package com.santi.b2chat.repository;

import com.santi.b2chat.model.Order;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    // items + items.product se necesitan siempre que se arma un
    // OrderResponse (OrderService.toOrderResponse) -- @EntityGraph los
    // trae en una sola consulta con JOIN, evitando el lazy loading
    // encadenado (1 query por orden para items + 1 por producto).
    @EntityGraph(attributePaths = {"items", "items.product"})
    @Override
    Optional<Order> findById(Long id);

    @EntityGraph(attributePaths = {"items", "items.product"})
    List<Order> findByUserId(Long userId);
}
