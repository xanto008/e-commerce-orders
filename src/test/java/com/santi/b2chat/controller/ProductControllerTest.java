package com.santi.b2chat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.santi.b2chat.dto.product.ProductRequest;
import com.santi.b2chat.model.Order;
import com.santi.b2chat.model.OrderItem;
import com.santi.b2chat.model.OrderStatus;
import com.santi.b2chat.model.Product;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.OrderRepository;
import com.santi.b2chat.repository.ProductRepository;
import com.santi.b2chat.repository.UserRepository;
import com.santi.b2chat.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// /products no tiene concepto de "dueño" -- cualquier usuario autenticado
// puede administrar productos. Por eso alcanza con un token de un id
// arbitrario (no hace falta un User real en la BD: JwtAuthFilter solo
// valida la firma/expiracion del token, no que el id exista).
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductControllerTest {

    private static final Long ANY_USER_ID = 1L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private CacheManager cacheManager;

    private String bearerToken() {
        return "Bearer " + jwtService.generateToken(ANY_USER_ID);
    }

    // @Transactional revierte Postgres automaticamente entre tests, pero
    // Redis no participa de esa transaccion -- sin esto, el catalogo
    // cacheado por un test podria "filtrarse" al siguiente y hacerlo
    // fallar por una razon que no tiene nada que ver con su propia logica.
    @BeforeEach
    void limpiarCacheDeProductos() {
        cacheManager.getCache("products").clear();
    }

    @Test
    void shouldCreateProductAndReturn201() throws Exception {
        ProductRequest request = new ProductRequest("Teclado", "Mecanico", BigDecimal.valueOf(150000), 20);

        mockMvc.perform(post("/products")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.stock").value(20));
    }

    @Test
    void shouldRejectWithoutTokenWith401() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldListProducts() throws Exception {
        productRepository.save(new Product(null, "Mouse", null, BigDecimal.valueOf(50000), 10));

        mockMvc.perform(get("/products")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void shouldUpdateAnExistingProduct() throws Exception {
        Product product = productRepository.save(new Product(null, "Mouse", null, BigDecimal.valueOf(50000), 10));
        ProductRequest request = new ProductRequest("Mouse Pro", "Version actualizada", BigDecimal.valueOf(60000), 15);

        mockMvc.perform(put("/products/{id}", product.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mouse Pro"))
                .andExpect(jsonPath("$.stock").value(15));
    }

    @Test
    void shouldReturn404WhenUpdatingNonExistentProduct() throws Exception {
        ProductRequest request = new ProductRequest("Mouse", null, BigDecimal.TEN, 1);

        mockMvc.perform(put("/products/{id}", 99999L)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldDeleteProductWithNoAssociatedOrders() throws Exception {
        Product product = productRepository.save(new Product(null, "Mouse", null, BigDecimal.valueOf(50000), 10));

        mockMvc.perform(delete("/products/{id}", product.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldRejectDeletingProductAlreadyReferencedInAnOrderWith409() throws Exception {
        Product product = productRepository.save(new Product(null, "Mouse", null, BigDecimal.valueOf(50000), 10));
        User user = userRepository.save(new User(null, "comprador@correo.com", "Comprador", "Calle 1", null));

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);
        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setQuantity(1);
        item.setUnitPrice(product.getPrice());
        order.getItems().add(item);
        orderRepository.save(order);

        mockMvc.perform(delete("/products/{id}", product.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("ya esta referenciado")));
    }
}
