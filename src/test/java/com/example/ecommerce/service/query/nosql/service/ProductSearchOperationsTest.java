package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductSearchOperationsTest {

    @Mock
    private ProductSearchOperations productSearchOperations;

    @Mock
    private ProductNoSqlMapper productNoSqlMapper;

    @InjectMocks
    private ProductNoSqlQueryService productNoSqlQueryService;

    private ProductDocument document1;
    private ProductDocument document2;
    private ProductDto.ProductSummary summary1;
    private ProductDto.ProductSummary summary2;

    @BeforeEach
    void setUp() {
        document1 = ProductDocument.builder()
                .id(1L)
                .name("Product 1")
                .slug("product-1")
                .shortDescription("Description 1")
                .createdAt(LocalDateTime.of(2024, 1, 1, 0, 0))
                .status("ACTIVE")
                .price(ProductDocument.PriceInfo.builder()
                        .basePrice(BigDecimal.valueOf(10000))
                        .salePrice(BigDecimal.valueOf(9000))
                        .currency("KRW")
                        .build())
                .seller(ProductDocument.SellerInfo.builder()
                        .id(1L)
                        .name("Seller 1")
                        .build())
                .brand(ProductDocument.BrandInfo.builder()
                        .id(1L)
                        .name("Brand 1")
                        .build())
                .rating(ProductDocument.RatingSummary.builder()
                        .average(4.5)
                        .count(100)
                        .build())
                .build();

        document2 = ProductDocument.builder()
                .id(2L)
                .name("Product 2")
                .slug("product-2")
                .shortDescription("Description 2")
                .createdAt(LocalDateTime.of(2024, 2, 1, 0, 0))
                .status("ACTIVE")
                .price(ProductDocument.PriceInfo.builder()
                        .basePrice(BigDecimal.valueOf(20000))
                        .salePrice(BigDecimal.valueOf(18000))
                        .currency("KRW")
                        .build())
                .seller(ProductDocument.SellerInfo.builder()
                        .id(2L)
                        .name("Seller 2")
                        .build())
                .brand(ProductDocument.BrandInfo.builder()
                        .id(2L)
                        .name("Brand 2")
                        .build())
                .rating(ProductDocument.RatingSummary.builder()
                        .average(4.0)
                        .count(50)
                        .build())
                .build();

        summary1 = ProductDto.ProductSummary.builder()
                .id(1L)
                .name("Product 1")
                .build();

        summary2 = ProductDto.ProductSummary.builder()
                .id(2L)
                .name("Product 2")
                .build();
    }

    @Test
    @DisplayName("최신 상품 조회 - 정상 케이스")
    void getNewProducts_ShouldReturnLatestProducts() {
        when(productSearchOperations.findLatestProducts(anyInt()))
                .thenReturn(List.of(document1, document2));
        when(productNoSqlMapper.toProductSummaryDto(document1)).thenReturn(summary1);
        when(productNoSqlMapper.toProductSummaryDto(document2)).thenReturn(summary2);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getNewProducts();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(1L);
        assertThat(result.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("인기 상품 조회 - 정상 케이스")
    void getPopularProducts_ShouldReturnPopularProducts() {
        when(productSearchOperations.findPopularProducts(anyInt()))
                .thenReturn(List.of(document1, document2));
        when(productNoSqlMapper.toProductSummaryDto(document1)).thenReturn(summary1);
        when(productNoSqlMapper.toProductSummaryDto(document2)).thenReturn(summary2);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getPopularProducts();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(1L);
        assertThat(result.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("카테고리별 상품 조회 - 정상 케이스")
    void getProductsByCategory_ShouldReturnProductsByCategory() {
        when(productSearchOperations.findProductsByCategory(1L, anyInt()))
                .thenReturn(List.of(document1));
        when(productNoSqlMapper.toProductSummaryDto(document1)).thenReturn(summary1);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getProductsByCategory(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("카테고리별 상품 조회 - 데이터 없음")
    void getProductsByCategory_ShouldReturnEmptyWhenNoProducts() {
        when(productSearchOperations.findProductsByCategory(999L, anyInt()))
                .thenReturn(List.of());

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getProductsByCategory(999L);

        assertThat(result).isEmpty();
    }
}
