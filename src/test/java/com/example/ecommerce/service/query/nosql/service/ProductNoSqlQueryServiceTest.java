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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProductNoSqlQueryService 단위 테스트")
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

    private ProductDocument createProductDocument(Long id) {
        return ProductDocument.builder()
                .id(id)
                .name("상품" + id)
                .status("ACTIVE")
                .build();
    }

    @Test
    @DisplayName("getNewProducts - 최신 상품을 조회하여 ProductSummary 로 매핑한다")
    void getNewProducts_returnsMappedSummaries() {
        ProductDocument doc1 = createProductDocument(1L);
        ProductDocument doc2 = createProductDocument(2L);
        ProductDto.ProductSummary summary1 = ProductDto.ProductSummary.builder().id(1L).name("상품1").build();
        ProductDto.ProductSummary summary2 = ProductDto.ProductSummary.builder().id(2L).name("상품2").build();

        when(productSearchOperations.findNewProducts(5)).thenReturn(List.of(doc1, doc2));
        when(productNoSqlMapper.toProductSummaryDto(doc1)).thenReturn(summary1);
        when(productNoSqlMapper.toProductSummaryDto(doc2)).thenReturn(summary2);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getNewProducts();

        assertThat(result).containsExactly(summary1, summary2);
        verify(productSearchOperations).findNewProducts(5);
    }

    @Test
    @DisplayName("getNewProducts - 조회 결과가 비면 빈 리스트를 반환한다")
    void getNewProducts_emptyResult_returnsEmptyList() {
        when(productSearchOperations.findNewProducts(5)).thenReturn(List.of());

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getNewProducts();

        assertThat(result).isEmpty();
        verify(productSearchOperations).findNewProducts(5);
        verifyNoInteractions(productNoSqlMapper);
    }

    @Test
    @DisplayName("getPopularProducts - 인기 상품을 조회하여 ProductSummary 로 매핑한다")
    void getPopularProducts_returnsMappedSummaries() {
        ProductDocument doc1 = createProductDocument(1L);
        ProductDocument doc2 = createProductDocument(2L);
        ProductDto.ProductSummary summary1 = ProductDto.ProductSummary.builder().id(1L).name("상품1").build();
        ProductDto.ProductSummary summary2 = ProductDto.ProductSummary.builder().id(2L).name("상품2").build();

        when(productSearchOperations.findPopularProducts(5)).thenReturn(List.of(doc1, doc2));
        when(productNoSqlMapper.toProductSummaryDto(doc1)).thenReturn(summary1);
        when(productNoSqlMapper.toProductSummaryDto(doc2)).thenReturn(summary2);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getPopularProducts();

        assertThat(result).containsExactly(summary1, summary2);
        verify(productSearchOperations).findPopularProducts(5);
    }

    @Test
    @DisplayName("getPopularProducts - 조회 결과가 비면 빈 리스트를 반환한다")
    void getPopularProducts_emptyResult_returnsEmptyList() {
        when(productSearchOperations.findPopularProducts(5)).thenReturn(List.of());

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getPopularProducts();

        assertThat(result).isEmpty();
        verify(productSearchOperations).findPopularProducts(5);
        verifyNoInteractions(productNoSqlMapper);
    }
}
