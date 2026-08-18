package com.santi.b2chat.service;

import com.santi.b2chat.dto.product.ProductRequest;
import com.santi.b2chat.dto.product.ProductResponse;
import com.santi.b2chat.exception.InsufficientStockException;
import com.santi.b2chat.exception.ProductInUseException;
import com.santi.b2chat.exception.ProductNotFoundException;
import com.santi.b2chat.model.Product;
import com.santi.b2chat.repository.OrderItemRepository;
import com.santi.b2chat.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private static final String PRODUCTS_CACHE = "products";

    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;

    // El catalogo completo queda cacheado -- create/update/delete lo
    // invalidan entero (allEntries) en vez de intentar actualizarlo en
    // el lugar, porque el valor cacheado es "la lista completa", no un
    // producto individual por id.
    @CacheEvict(value = PRODUCTS_CACHE, allEntries = true)
    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());

        Product saved = productRepository.save(product);
        log.info("Producto creado: id={}", saved.getId());
        return toProductResponse(saved);
    }

    @Cacheable(PRODUCTS_CACHE)
    @Transactional(readOnly = true)
    public List<ProductResponse> findAll() {
        log.info("Consultando catalogo de productos en la BD (cache miss)");
        return productRepository.findAll().stream()
                .map(this::toProductResponse)
                .toList();
    }

    @CacheEvict(value = PRODUCTS_CACHE, allEntries = true)
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findProductById(id);
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());

        Product updated = productRepository.save(product);
        log.info("Producto actualizado: id={}", id);
        return toProductResponse(updated);
    }

    @CacheEvict(value = PRODUCTS_CACHE, allEntries = true)
    @Transactional
    public void delete(Long id) {
        Product product = findProductById(id);

        // Un producto ya referenciado en algun pedido no se puede borrar,
        // sin importar el estado de esa orden -- se preserva por
        // trazabilidad (facturacion, historial). Un catalogo real
        // resolveria esto inactivando el producto (flag "active") en vez
        // de eliminarlo; ese mecanismo no esta implementado.
        if (orderItemRepository.existsByProductId(id)) {
            log.warn("Intento de eliminar producto referenciado en pedidos: id={}", id);
            throw new ProductInUseException(id);
        }

        productRepository.delete(product);
        log.info("Producto eliminado: id={}", id);
    }

    @Transactional
    public Product decreaseStock(Long productId, int quantity) {
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> {
                    log.warn("Producto no encontrado: id={}", productId);
                    return new ProductNotFoundException(productId);
                });

        if (product.getStock() < quantity) {
            log.warn("Stock insuficiente: productId={}, solicitado={}, disponible={}",
                    productId, quantity, product.getStock());
            throw new InsufficientStockException(productId, quantity, product.getStock());
        }

        product.setStock(product.getStock() - quantity);
        Product updated = productRepository.save(product);
        log.info("Stock descontado: productId={}, cantidad={}, stockRestante={}",
                productId, quantity, updated.getStock());
        return updated;
    }

    // Chequeo de lectura, SIN lock — validacion "best-effort" para dar
    // feedback rapido y sincrono. La verificacion atomica real (con
    // PESSIMISTIC_WRITE) sigue siendo decreaseStock(), que es quien
    // efectivamente descuenta el stock dentro del flujo async.
    @Transactional(readOnly = true)
    public void assertStockAvailable(Long productId, int quantity) {
        Product product = findProductById(productId);
        if (product.getStock() < quantity) {
            log.warn("Stock insuficiente (validacion previa): productId={}, solicitado={}, disponible={}",
                    productId, quantity, product.getStock());
            throw new InsufficientStockException(productId, quantity, product.getStock());
        }
    }

    private Product findProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Producto no encontrado: id={}", id);
                    return new ProductNotFoundException(id);
                });
    }

    private ProductResponse toProductResponse(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getDescription(),
                product.getPrice(), product.getStock());
    }
}
