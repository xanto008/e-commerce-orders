package com.santi.b2chat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.santi.b2chat.config.TestAsyncConfig;
import com.santi.b2chat.dto.order.OrderItemRequest;
import com.santi.b2chat.dto.order.OrderRequest;
import com.santi.b2chat.dto.order.OrderStatusUpdateRequest;
import com.santi.b2chat.model.Order;
import com.santi.b2chat.model.OrderItem;
import com.santi.b2chat.model.OrderStatus;
import com.santi.b2chat.model.Product;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.OrderRepository;
import com.santi.b2chat.repository.ProductRepository;
import com.santi.b2chat.repository.UserRepository;
import com.santi.b2chat.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// @Import(TestAsyncConfig.class): reemplaza el executor de @Async por uno
// sincrono solo en este test -- sin esto, el POST /orders devolveria el
// 202 pero la creacion real (en otro hilo) todavia no habria terminado en
// el momento de hacer las aserciones sobre la BD, mas abajo.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestAsyncConfig.class)
@Transactional
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private JwtService jwtService;

    private String bearerTokenFor(Long userId) {
        return "Bearer " + jwtService.generateToken(userId);
    }

    @Test
    void shouldAcceptAValidOrderAndActuallyCreateItInTheDb() throws Exception {
        User user = userRepository.save(new User(null, "buyer1@correo.com", "Buyer", "Calle 1", null));
        Product product = productRepository.save(new Product(null, "Mouse", null, BigDecimal.valueOf(50000), 10));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(product.getId(), 3)));

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(user.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").exists());

        // Gracias al TestAsyncConfig, en este punto el flujo async ya
        // termino de correr -- se verifica el efecto real sin polling.
        Product updatedProduct = productRepository.findById(product.getId()).orElseThrow();
        assertThat(updatedProduct.getStock()).isEqualTo(7);

        List<Order> usersOrders = orderRepository.findByUserId(user.getId());
        assertThat(usersOrders).hasSize(1);
        assertThat(usersOrders.get(0).getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(usersOrders.get(0).getItems()).hasSize(1);
    }

    @Test
    void shouldRejectWithoutTokenWith401() throws Exception {
        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(1L, 1)));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectSynchronouslyWithInsufficientStockWith409() throws Exception {
        User user = userRepository.save(new User(null, "buyer2@correo.com", "Buyer", "Calle 1", null));
        Product product = productRepository.save(new Product(null, "Mouse", null, BigDecimal.valueOf(50000), 2));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(product.getId(), 10)));

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(user.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();
        assertThat(unchangedProduct.getStock()).isEqualTo(2);
        assertThat(orderRepository.findByUserId(user.getId())).isEmpty();
    }

    @Test
    void shouldRejectWithNonExistentProductWith404() throws Exception {
        User user = userRepository.save(new User(null, "buyer3@correo.com", "Buyer", "Calle 1", null));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(999999L, 1)));

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(user.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldGetOwnOrderById() throws Exception {
        User user = userRepository.save(new User(null, "buyer4@correo.com", "Buyer", "Calle 1", null));
        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);
        orderRepository.save(order);

        mockMvc.perform(get("/orders/{id}", order.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void shouldRejectViewingAnotherUsersOrderWith403() throws Exception {
        User owner = userRepository.save(new User(null, "owner@correo.com", "Owner", "Calle 1", null));
        User otherUser = userRepository.save(new User(null, "other@correo.com", "Other", "Calle 2", null));

        Order order = new Order();
        order.setUser(owner);
        order.setStatus(OrderStatus.PENDING);
        orderRepository.save(order);

        mockMvc.perform(get("/orders/{id}", order.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(otherUser.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldListOnlyTheAuthenticatedUsersOrders() throws Exception {
        User ownUser = userRepository.save(new User(null, "own2@correo.com", "Own", "Calle 1", null));
        User otherUser = userRepository.save(new User(null, "other2@correo.com", "Other", "Calle 2", null));

        Order ownOrder = new Order();
        ownOrder.setUser(ownUser);
        ownOrder.setStatus(OrderStatus.PENDING);
        orderRepository.save(ownOrder);

        Order otherUsersOrder = new Order();
        otherUsersOrder.setUser(otherUser);
        otherUsersOrder.setStatus(OrderStatus.PENDING);
        orderRepository.save(otherUsersOrder);

        mockMvc.perform(get("/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(ownUser.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].userId").value(ownUser.getId()));
    }

    // Regresion especifica para el riesgo de @EntityGraph sobre una
    // coleccion *-to-many (items): si Hibernate no deduplicara bien el
    // JOIN, una orden con 2 items apareceria 2 veces en la lista.
    @Test
    void shouldNotDuplicateOrderWhenFetchingMultipleItemsWithEntityGraph() throws Exception {
        User user = userRepository.save(new User(null, "multiitem@correo.com", "Multi", "Calle 1", null));
        Product productA = productRepository.save(new Product(null, "Teclado", null, BigDecimal.valueOf(100000), 10));
        Product productB = productRepository.save(new Product(null, "Mouse", null, BigDecimal.valueOf(50000), 10));

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);

        OrderItem item1 = new OrderItem();
        item1.setOrder(order);
        item1.setProduct(productA);
        item1.setQuantity(1);
        item1.setUnitPrice(productA.getPrice());
        order.getItems().add(item1);

        OrderItem item2 = new OrderItem();
        item2.setOrder(order);
        item2.setProduct(productB);
        item2.setQuantity(2);
        item2.setUnitPrice(productB.getPrice());
        order.getItems().add(item2);

        orderRepository.save(order);

        mockMvc.perform(get("/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].items", hasSize(2)));
    }

    @Test
    void shouldUpdateOrderStatusToCompleted() throws Exception {
        User user = userRepository.save(new User(null, "buyer5@correo.com", "Buyer", "Calle 1", null));
        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);
        orderRepository.save(order);

        OrderStatusUpdateRequest request = new OrderStatusUpdateRequest(OrderStatus.COMPLETED);

        mockMvc.perform(put("/orders/{id}/status", order.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerTokenFor(user.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }
}
