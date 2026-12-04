package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductNoSqlQueryServiceTest {
    @Mock
    private ProductDocumentOperations productDocumentOperations;
    @Mock
    private SellerDocumentRepository sellerDocumentRepository;
    @Mock
    private ProductNoSqlMapper productNoSqlMapper;
    @Mock
    private BrandDocumentRepository brandDocumentRepository;
    @Mock
    private ProductSearchOperations productSearchOperations;
    @InjectMocks
    private ProductNoSqlQueryService productNoSqlQueryService;

    @Test
    @DisplayName("최신 상품을 MongoDB 생성일 순으로 최대 5개 조회한다")
    void shouldReturnLatestProducts() {
        ProductDocument document = ProductDocument.builder().id(1L).build();
        ProductDto.ProductSummary summary = ProductDto.ProductSummary.builder().id(1L).build();
        when(productSearchOperations.findLatestProducts(5)).thenReturn(List.of(document));
        when(productNoSqlMapper.toProductSummaryDto(document)).thenReturn(summary);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getNewProducts();

        assertThat(result).containsExactly(summary);
        verify(productSearchOperations).findLatestProducts(5);
    }

    @Test
    @DisplayName("리뷰가 있는 인기 상품이 없으면 빈 목록을 반환한다")
    void shouldReturnEmptyPopularProducts() {
        when(productSearchOperations.findPopularProducts(5)).thenReturn(List.of());

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getPopularProducts();

        assertThat(result).isEmpty();
        verify(productSearchOperations).findPopularProducts(5);
    }
}
