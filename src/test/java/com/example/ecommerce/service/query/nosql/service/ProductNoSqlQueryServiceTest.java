package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
    @Mock
    private CategoryDocumentRepository categoryDocumentRepository;

    @InjectMocks
    private ProductNoSqlQueryService productNoSqlQueryService;

    @Test
    @DisplayName("인기 상품 조회: 평점/리뷰수 기준 정렬 결과를 페이징하여 반환한다")
    void getPopularProducts_success() {
        // given
        ProductQuery.GetPopularProducts query = ProductQuery.GetPopularProducts.builder()
                .pagination(PaginationDto.PaginationRequest.builder().page(1).size(10).build())
                .build();

        ProductDocument doc1 = ProductDocument.builder()
                .id(1L).name("인기상품1").status("ACTIVE").createdAt(LocalDateTime.now())
                .build();
        ProductDocument doc2 = ProductDocument.builder()
                .id(2L).name("인기상품2").status("ACTIVE").createdAt(LocalDateTime.now())
                .build();

        Page<ProductDocument> page = new PageImpl<>(List.of(doc1, doc2), PageRequest.of(0, 10), 2);

        when(productSearchOperations.findPopularProducts(query)).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(doc1))
                .thenReturn(ProductDto.ProductSummary.builder().id(1L).name("인기상품1").build());
        when(productNoSqlMapper.toProductSummaryDto(doc2))
                .thenReturn(ProductDto.ProductSummary.builder().id(2L).name("인기상품2").build());

        // when
        ProductResponse.GetProductList result = productNoSqlQueryService.getPopularProducts(query);

        // then
        assertThat(result.getItems()).hasSize(2);
        assertThat(result.getItems().get(0).getId()).isEqualTo(1L);
        assertThat(result.getItems().get(1).getId()).isEqualTo(2L);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(2);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(1);
    }

    @Test
    @DisplayName("최신 상품 조회: 등록일 기준 정렬 결과를 페이징하여 반환한다")
    void getRecentProducts_success() {
        // given
        ProductQuery.GetRecentProducts query = ProductQuery.GetRecentProducts.builder()
                .pagination(PaginationDto.PaginationRequest.builder().page(1).size(5).build())
                .build();

        ProductDocument doc = ProductDocument.builder()
                .id(10L).name("최신상품").status("ACTIVE").createdAt(LocalDateTime.now())
                .build();

        Page<ProductDocument> page = new PageImpl<>(List.of(doc), PageRequest.of(0, 5), 1);

        when(productSearchOperations.findRecentProducts(query)).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(doc))
                .thenReturn(ProductDto.ProductSummary.builder().id(10L).name("최신상품").build());

        // when
        ProductResponse.GetProductList result = productNoSqlQueryService.getRecentProducts(query);

        // then
        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getItems().get(0).getId()).isEqualTo(10L);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(1);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(1);
    }

    @Test
    @DisplayName("카테고리별 상품 조회: 카테고리 정보와 상품 목록을 함께 반환한다")
    void getProductsByCategory_success() {
        // given
        Long categoryId = 5L;
        ProductQuery.GetProductsByCategory query = ProductQuery.GetProductsByCategory.builder()
                .categoryId(categoryId)
                .pagination(PaginationDto.PaginationRequest.builder().page(1).size(10).build())
                .build();

        ProductDocument doc = ProductDocument.builder()
                .id(100L).name("카테고리상품").status("ACTIVE").createdAt(LocalDateTime.now())
                .build();

        Page<ProductDocument> page = new PageImpl<>(List.of(doc), PageRequest.of(0, 10), 1);

        CategoryDocument categoryDoc = CategoryDocument.builder()
                .id(categoryId).name("전자기기").slug("electronics").description("전자기기 카테고리")
                .level(1).imageUrl("img.png").build();

        when(productSearchOperations.findProductsByCategory(query)).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(doc))
                .thenReturn(ProductDto.ProductSummary.builder().id(100L).name("카테고리상품").build());
        when(categoryDocumentRepository.findById(categoryId)).thenReturn(Optional.of(categoryDoc));

        // when
        ProductResponse.CategoryProducts result = productNoSqlQueryService.getProductsByCategory(query);

        // then
        assertThat(result.getCategory().getId()).isEqualTo(categoryId);
        assertThat(result.getCategory().getName()).isEqualTo("전자기기");
        assertThat(result.getCategory().getSlug()).isEqualTo("electronics");
        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getItems().get(0).getId()).isEqualTo(100L);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(1);
    }

    @Test
    @DisplayName("카테고리별 상품 조회: 카테고리가 존재하지 않으면 ResourceNotFoundException 발생")
    void getProductsByCategory_categoryNotFound_throwsException() {
        // given
        Long categoryId = 999L;
        ProductQuery.GetProductsByCategory query = ProductQuery.GetProductsByCategory.builder()
                .categoryId(categoryId)
                .pagination(PaginationDto.PaginationRequest.builder().page(1).size(10).build())
                .build();

        Page<ProductDocument> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);

        when(productSearchOperations.findProductsByCategory(query)).thenReturn(emptyPage);
        when(categoryDocumentRepository.findById(categoryId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> productNoSqlQueryService.getProductsByCategory(query))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Category")
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("인기 상품 조회: 결과가 없으면 빈 목록을 반환한다")
    void getPopularProducts_emptyResult() {
        // given
        ProductQuery.GetPopularProducts query = ProductQuery.GetPopularProducts.builder()
                .pagination(PaginationDto.PaginationRequest.builder().page(1).size(10).build())
                .build();

        Page<ProductDocument> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);

        when(productSearchOperations.findPopularProducts(query)).thenReturn(emptyPage);

        // when
        ProductResponse.GetProductList result = productNoSqlQueryService.getPopularProducts(query);

        // then
        assertThat(result.getItems()).isEmpty();
        assertThat(result.getPagination().getTotalItems()).isEqualTo(0);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(0);
    }
}
