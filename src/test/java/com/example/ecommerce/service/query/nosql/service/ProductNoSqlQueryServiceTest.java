package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
    @DisplayName("최신 상품은 생성일순 조회 결과를 요약 DTO로 변환한다")
    void shouldMapLatestProductDocuments() {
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
    void shouldReturnEmptyListWhenPopularProductsDoNotExist() {
        when(productSearchOperations.findPopularProducts(5)).thenReturn(List.of());

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getPopularProducts();

        assertThat(result).isEmpty();
        verifyNoInteractions(productNoSqlMapper);
    }

    @Test
    @DisplayName("카테고리 조회는 카테고리 필터와 페이지 정보를 유지한다")
    void shouldBuildCategoryQueryAndPaginationResponse() {
        PaginationDto.PaginationRequest pagination = PaginationDto.PaginationRequest.builder()
                .page(2)
                .size(2)
                .sort("created_at:desc")
                .build();
        ProductDocument document = ProductDocument.builder().id(3L).build();
        ProductDto.ProductSummary summary = ProductDto.ProductSummary.builder().id(3L).build();
        when(productSearchOperations.searchProductsByConditions(any()))
                .thenReturn(new PageImpl<>(List.of(document), PageRequest.of(1, 2), 5));
        when(productNoSqlMapper.toProductSummaryDto(document)).thenReturn(summary);

        ProductResponse.GetProductList result =
                productNoSqlQueryService.getProductsByCategory(7L, pagination);

        ArgumentCaptor<ProductQuery.ListProducts> captor =
                ArgumentCaptor.forClass(ProductQuery.ListProducts.class);
        verify(productSearchOperations).searchProductsByConditions(captor.capture());
        assertThat(captor.getValue().getCategory()).containsExactly(7L);
        assertThat(captor.getValue().getPagination()).isSameAs(pagination);
        assertThat(result.getItems()).containsExactly(summary);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(5);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(2);
        assertThat(result.getPagination().getPerPage()).isEqualTo(2);
    }
}
