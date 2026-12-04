package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.ProductDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProductNoSqlQueryServiceTest {

    @Mock
    private ProductDocumentRepository productDocumentRepository;

    @Mock
    private ProductNoSqlMapper productNoSqlMapper;

    @InjectMocks
    private ProductNoSqlQueryService productNoSqlQueryService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("인기 상품 조회 성공")
    void getPopularProducts_Success() {
        // Given
        List<ProductDocument> mockDocuments = List.of(
            createMockProductDocument(1L, 100, 50),
            createMockProductDocument(2L, 90, 45)
        );
        List<ProductDto.ProductSummary> mockDtos = List.of(
            createMockProductSummary(1L),
            createMockProductSummary(2L)
        );

        when(productDocumentRepository.findTopByOrderByViewCountDescPurchaseCountDesc(any(Pageable.class)))
                .thenReturn(mockDocuments);
        when(productNoSqlMapper.toProductSummaryDto(mockDocuments.get(0))).thenReturn(mockDtos.get(0));
        when(productNoSqlMapper.toProductSummaryDto(mockDocuments.get(1))).thenReturn(mockDtos.get(1));

        // When
        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getPopularProducts();

        // Then
        assertEquals(2, result.size());
        verify(productDocumentRepository, times(1)).findTopByOrderByViewCountDescPurchaseCountDesc(any(Pageable.class));
    }

    @Test
    @DisplayName("최신 상품 조회 성공")
    void getNewProducts_Success() {
        // Given
        List<ProductDocument> mockDocuments = List.of(
            createMockProductDocument(3L, 0, 0),
            createMockProductDocument(4L, 0, 0)
        );
        List<ProductDto.ProductSummary> mockDtos = List.of(
            createMockProductSummary(3L),
            createMockProductSummary(4L)
        );

        when(productDocumentRepository.findByOrderByCreatedAtDesc(any(Pageable.class)))
                .thenReturn(mockDocuments);
        when(productNoSqlMapper.toProductSummaryDto(mockDocuments.get(0))).thenReturn(mockDtos.get(0));
        when(productNoSqlMapper.toProductSummaryDto(mockDocuments.get(1))).thenReturn(mockDtos.get(1));

        // When
        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getNewProducts();

        // Then
        assertEquals(2, result.size());
        verify(productDocumentRepository, times(1)).findByOrderByCreatedAtDesc(any(Pageable.class));
    }

    @Test
    @DisplayName("카테고리별 상품 조회 성공 (latest)")
    void getProductsByCategory_Latest_Success() {
        // Given
        Long categoryId = 1L;
        List<ProductDocument> mockDocuments = List.of(
            createMockProductDocument(5L, 0, 0)
        );
        List<ProductDto.ProductSummary> mockDtos = List.of(createMockProductSummary(5L));

        when(productDocumentRepository.findByCategoriesIdOrderByCreatedAtDesc(eq(categoryId), any(Pageable.class)))
                .thenReturn(mockDocuments);
        when(productNoSqlMapper.toProductSummaryDto(any(ProductDocument.class)))
                .thenReturn(mockDtos.get(0));

        // When
        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getProductsByCategory(categoryId, "latest", 10);

        // Then
        assertEquals(1, result.size());
        verify(productDocumentRepository, times(1)).findByCategoriesIdOrderByCreatedAtDesc(eq(categoryId), any(Pageable.class));
    }

    @Test
    @DisplayName("카테고리별 상품 조회 성공 (popular)")
    void getProductsByCategory_Popular_Success() {
        // Given
        Long categoryId = 1L;
        List<ProductDocument> mockDocuments = List.of(
            createMockProductDocument(6L, 200, 100)
        );
        List<ProductDto.ProductSummary> mockDtos = List.of(createMockProductSummary(6L));

        when(productDocumentRepository.findByCategoryIdOrderByViewCountDescPurchaseCountDesc(eq(categoryId), any(Pageable.class)))
                .thenReturn(mockDocuments);
        when(productNoSqlMapper.toProductSummaryDto(any(ProductDocument.class)))
                .thenReturn(mockDtos.get(0));

        // When
        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getProductsByCategory(categoryId, "popular", 10);

        // Then
        assertEquals(1, result.size());
        verify(productDocumentRepository, times(1)).findByCategoryIdOrderByViewCountDescPurchaseCountDesc(eq(categoryId), any(Pageable.class));
    }

    private ProductDocument createMockProductDocument(Long id, Integer viewCount, Integer purchaseCount) {
        ProductDocument document = new ProductDocument();
        document.setId(id);
        document.setViewCount(viewCount);
        document.setPurchaseCount(purchaseCount);
        document.setCreatedAt(LocalDateTime.now());
        return document;
    }

    private ProductDto.ProductSummary createMockProductSummary(Long id) {
        ProductDto.ProductSummary summary = new ProductDto.ProductSummary();
        summary.setId(id);
        summary.setName("Test Product " + id);
        return summary;
    }
}
