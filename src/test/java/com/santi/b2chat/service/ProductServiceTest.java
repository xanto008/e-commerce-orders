package com.santi.b2chat.service;

import com.santi.b2chat.dto.product.ProductRequest;
import com.santi.b2chat.dto.product.ProductResponse;
import com.santi.b2chat.exception.InsufficientStockException;
import com.santi.b2chat.exception.ProductInUseException;
import com.santi.b2chat.exception.ProductNotFoundException;
import com.santi.b2chat.model.Product;
import com.santi.b2chat.repository.OrderItemRepository;
import com.santi.b2chat.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void create_shouldSaveAndReturnTheCreatedProduct() {
        ProductRequest request = new ProductRequest("Mouse", "Mouse inalambrico", BigDecimal.valueOf(50000), 10);
        Product saved = new Product(1L, "Mouse", "Mouse inalambrico", BigDecimal.valueOf(50000), 10);
        when(productRepository.save(any(Product.class))).thenReturn(saved);

        ProductResponse response = productService.create(request);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getStock()).isEqualTo(10);
    }

    @Test
    void delete_shouldDeleteProductWhenNotReferencedInAnyOrder() {
        Product product = new Product(1L, "Mouse", null, BigDecimal.TEN, 5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(orderItemRepository.existsByProductId(1L)).thenReturn(false);

        productService.delete(1L);

        verify(productRepository, times(1)).delete(product);
    }

    @Test
    void delete_shouldThrowProductInUseExceptionWhenReferencedInAnOrder() {
        Product product = new Product(1L, "Mouse", null, BigDecimal.TEN, 5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(orderItemRepository.existsByProductId(1L)).thenReturn(true);

        assertThatThrownBy(() -> productService.delete(1L))
                .isInstanceOf(ProductInUseException.class);

        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void delete_shouldThrowProductNotFoundExceptionWhenProductDoesNotExist() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.delete(99L))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void decreaseStock_shouldDeductTheRequestedQuantity() {
        Product product = new Product(1L, "Mouse", null, BigDecimal.TEN, 10);
        when(productRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product updated = productService.decreaseStock(1L, 4);

        assertThat(updated.getStock()).isEqualTo(6);
    }

    @Test
    void decreaseStock_shouldThrowInsufficientStockExceptionWhenStockIsNotEnough() {
        Product product = new Product(1L, "Mouse", null, BigDecimal.TEN, 3);
        when(productRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.decreaseStock(1L, 10))
                .isInstanceOf(InsufficientStockException.class);

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void decreaseStock_shouldThrowProductNotFoundExceptionWhenProductDoesNotExist() {
        when(productRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.decreaseStock(99L, 1))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void assertStockAvailable_shouldNotThrowWhenStockIsSufficient() {
        Product product = new Product(1L, "Mouse", null, BigDecimal.TEN, 10);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        productService.assertStockAvailable(1L, 5);
    }

    @Test
    void assertStockAvailable_shouldThrowInsufficientStockExceptionWhenNotEnough() {
        Product product = new Product(1L, "Mouse", null, BigDecimal.TEN, 2);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.assertStockAvailable(1L, 5))
                .isInstanceOf(InsufficientStockException.class);
    }
}
