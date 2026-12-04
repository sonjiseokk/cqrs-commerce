package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class ProductControllerTest {

    @Mock
    private ProductNoSqlQueryService productNoSqlQueryService;

    @InjectMocks
    private ProductController productController;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("인기 상품 조회 성공")
    void getPopularProducts_Success() {
        // Given
        List<ProductDto.ProductSummary> mockProducts = List.of(
            createMockProduct(1L, "인기 상품 1"),
            createMockProduct(2L, "인기 상품 2")
        );
        when(productNoSqlQueryService.getPopularProducts()).thenReturn(mockProducts);

        // When
        ResponseEntity<ApiResponse<?>> response = productController.getPopularProducts(20);

        // Then
        assertEquals(200, response.getStatusCodeValue());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        verify(productNoSqlQueryService, times(1)).getPopularProducts();
    }

    @Test
    @DisplayName("최신 상품 조회 성공")
    void getLatestProducts_Success() {
        // Given
        List<ProductDto.ProductSummary> mockProducts = List.of(
            createMockProduct(3L, "최신 상품 1"),
            createMockProduct(4L, "최신 상품 2")
        );
        when(productNoSqlQueryService.getNewProducts()).thenReturn(mockProducts);

        // When
        ResponseEntity<ApiResponse<?>> response = productController.getLatestProducts(20);

        // Then
        assertEquals(200, response.getStatusCodeValue());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        verify(productNoSqlQueryService, times(1)).getNewProducts();
    }

    @Test
    @DisplayName("카테고리별 상품 조회 성공")
    void getProductsByCategory_Success() {
        // Given
        Long categoryId = 1L;
        List<ProductDto.ProductSummary> mockProducts = List.of(
            createMockProduct(5L, "카테고리 상품 1"),
            createMockProduct(6L, "카테고리 상품 2")
        );
        when(productNoSqlQueryService.getProductsByCategory(categoryId, "latest", 20)).thenReturn(mockProducts);

        // When
        ResponseEntity<ApiResponse<?>> response = productController.getProductsByCategory(categoryId, "latest", 20);

        // Then
        assertEquals(200, response.getStatusCodeValue());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        verify(productNoSqlQueryService, times(1)).getProductsByCategory(categoryId, "latest", 20);
    }

    private ProductDto.ProductSummary createMockProduct(Long id, String name) {
        ProductDto.ProductSummary summary = new ProductDto.ProductSummary();
        summary.setId(id);
        summary.setName(name);
        return summary;
    }
}
