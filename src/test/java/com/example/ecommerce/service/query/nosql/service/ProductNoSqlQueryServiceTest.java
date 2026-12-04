package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
    @DisplayName("최신 상품을 MongoDB 조회 결과 순서대로 반환한다")
    void shouldReturnLatestProductsInQueryOrder() {
        ProductDocument first = ProductDocument.builder().id(2L).build();
        ProductDocument second = ProductDocument.builder().id(1L).build();
        ProductDto.ProductSummary firstSummary = ProductDto.ProductSummary.builder().id(2L).build();
        ProductDto.ProductSummary secondSummary = ProductDto.ProductSummary.builder().id(1L).build();
        when(productSearchOperations.findLatestProducts(10)).thenReturn(List.of(first, second));
        when(productNoSqlMapper.toProductSummaryDto(first)).thenReturn(firstSummary);
        when(productNoSqlMapper.toProductSummaryDto(second)).thenReturn(secondSummary);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getLatestProducts(10);

        assertThat(result).extracting(ProductDto.ProductSummary::getId).containsExactly(2L, 1L);
    }

    @Test
    @DisplayName("카테고리 상품의 1 기반 페이지 정보를 반환한다")
    void shouldReturnPagedProductsByCategory() {
        ProductDocument document = ProductDocument.builder().id(7L).build();
        ProductDto.ProductSummary summary = ProductDto.ProductSummary.builder().id(7L).build();
        PageRequest pageable = PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "createdAt"));
        when(productSearchOperations.findProductsByCategory(3L, pageable))
                .thenReturn(new PageImpl<>(List.of(document), pageable, 5));
        when(productNoSqlMapper.toProductSummaryDto(document)).thenReturn(summary);
        PaginationDto.PaginationRequest pagination = PaginationDto.PaginationRequest.builder()
                .page(2)
                .size(2)
                .sort("created_at:desc")
                .build();

        ProductResponse.GetProductList result = productNoSqlQueryService.getProductsByCategory(3L, pagination);

        assertThat(result.getItems()).extracting(ProductDto.ProductSummary::getId).containsExactly(7L);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(2);
        assertThat(result.getPagination().getPerPage()).isEqualTo(2);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(5);
        verify(productSearchOperations).findProductsByCategory(3L, pageable);
    }

    @Test
    @DisplayName("인기 상품 제한값이 허용 범위를 벗어나면 조회하지 않는다")
    void shouldRejectInvalidPopularProductLimit() {
        assertThatThrownBy(() -> productNoSqlQueryService.getPopularProducts(101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("limit must be between 1 and 100");
    }
}
