package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    private ProductDocument sampleDocument;
    private ProductDto.ProductSummary sampleSummary;

    @BeforeEach
    void setUp() {
        sampleDocument = ProductDocument.builder()
                .id(1L)
                .name("상품1")
                .slug("product-1")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();

        sampleSummary = ProductDto.ProductSummary.builder()
                .id(1L)
                .name("상품1")
                .slug("product-1")
                .status("ACTIVE")
                .build();
    }

    private Page<ProductDocument> pageOf(List<ProductDocument> content, Pageable pageable) {
        return new PageImpl<>(content, pageable, content.size());
    }

    @Test
    @DisplayName("인기 상품 목록 조회 성공")
    void getPopularProductList_success() {
        // given
        Pageable pageable = PageRequest.of(0, 10);
        Page<ProductDocument> page = pageOf(List.of(sampleDocument), pageable);
        when(productSearchOperations.findPopularProducts(pageable)).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(sampleDocument)).thenReturn(sampleSummary);

        // when
        ProductResponse.GetProductList result = productNoSqlQueryService.getPopularProductList(pageable);

        // then
        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getItems().get(0).getName()).isEqualTo("상품1");
        assertThat(result.getPagination().getTotalItems()).isEqualTo(1);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(1);
    }

    @Test
    @DisplayName("최신 상품 목록 조회 성공")
    void getLatestProductList_success() {
        // given
        Pageable pageable = PageRequest.of(0, 10);
        Page<ProductDocument> page = pageOf(List.of(sampleDocument), pageable);
        when(productSearchOperations.findLatestProducts(pageable)).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(sampleDocument)).thenReturn(sampleSummary);

        // when
        ProductResponse.GetProductList result = productNoSqlQueryService.getLatestProductList(pageable);

        // then
        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(1);
    }

    @Test
    @DisplayName("카테고리별 상품 목록 조회 성공")
    void getCategoryProductList_success() {
        // given
        Long categoryId = 5L;
        Pageable pageable = PageRequest.of(0, 10);
        Page<ProductDocument> page = pageOf(List.of(sampleDocument), pageable);
        when(productSearchOperations.findProductsByCategory(eq(categoryId), any(Pageable.class))).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(sampleDocument)).thenReturn(sampleSummary);

        // when
        ProductResponse.GetProductList result = productNoSqlQueryService.getCategoryProductList(categoryId, pageable);

        // then
        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(1);
    }

    @Test
    @DisplayName("카테고리별 상품 조회 - categoryId null이면 예외 발생")
    void getCategoryProductList_nullCategoryId_throws() {
        // given
        Pageable pageable = PageRequest.of(0, 10);

        // when & then
        assertThatThrownBy(() -> productNoSqlQueryService.getCategoryProductList(null, pageable))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("categoryId");
    }

    @Test
    @DisplayName("조회 결과가 없으면 빈 목록 반환")
    void getPopularProductList_empty() {
        // given
        Pageable pageable = PageRequest.of(0, 10);
        Page<ProductDocument> emptyPage = pageOf(List.of(), pageable);
        when(productSearchOperations.findPopularProducts(pageable)).thenReturn(emptyPage);

        // when
        ProductResponse.GetProductList result = productNoSqlQueryService.getPopularProductList(pageable);

        // then
        assertThat(result.getItems()).isEmpty();
        assertThat(result.getPagination().getTotalItems()).isEqualTo(0);
    }
}