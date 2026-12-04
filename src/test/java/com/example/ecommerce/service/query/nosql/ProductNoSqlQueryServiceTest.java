package com.example.ecommerce.service.query.nosql;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import com.example.ecommerce.service.query.nosql.service.ProductSearchOperations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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

    private ProductNoSqlQueryService service;

    @BeforeEach
    void setUp() {
        service = new ProductNoSqlQueryService(
                productDocumentOperations,
                sellerDocumentRepository,
                productNoSqlMapper,
                brandDocumentRepository,
                productSearchOperations
        );
    }

    @Test
    @DisplayName("인기 상품 목록: 리뷰 수 내림차순 고정 정렬 + 1-based 페이지/요청 사이즈 perPage 응답 매핑")
    void getPopularProductList_응답_매핑() {
        // given
        PaginationDto.PaginationRequest request = PaginationDto.PaginationRequest.builder()
                .page(2)
                .size(5)
                .build();

        ProductDocument doc1 = ProductDocument.builder().id(1L).name("P1").build();
        ProductDocument doc2 = ProductDocument.builder().id(2L).name("P2").build();
        Page<ProductDocument> page = new PageImpl<>(List.of(doc1, doc2), PageRequest.of(1, 5), 12);

        ProductDto.ProductSummary summary1 = ProductDto.ProductSummary.builder().id(1L).name("P1").build();
        ProductDto.ProductSummary summary2 = ProductDto.ProductSummary.builder().id(2L).name("P2").build();

        when(productSearchOperations.findPopularProducts(any())).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(doc1)).thenReturn(summary1);
        when(productNoSqlMapper.toProductSummaryDto(doc2)).thenReturn(summary2);

        // when
        ProductResponse.GetProductList response = service.getPopularProductList(request);

        // then — 쿼리 정렬 검증 (요청 sort 무시, 고정 정렬)
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productSearchOperations).findPopularProducts(pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(1); // 1-based page=2 → 0-based 1
        assertThat(pageable.getPageSize()).isEqualTo(5);
        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("rating.count"),
                Sort.Order.desc("id")
        );

        // then — 응답 매핑 검증
        assertThat(response.getItems()).containsExactly(summary1, summary2);
        assertThat(response.getPagination().getCurrentPage()).isEqualTo(2);
        assertThat(response.getPagination().getPerPage()).isEqualTo(5);
        assertThat(response.getPagination().getTotalItems()).isEqualTo(12);
        assertThat(response.getPagination().getTotalPages()).isEqualTo(3);
    }

    @Test
    @DisplayName("최신 상품 목록: 생성일 내림차순 고정 정렬 응답 매핑")
    void getNewProductList_응답_매핑() {
        // given
        PaginationDto.PaginationRequest request = PaginationDto.PaginationRequest.builder()
                .page(1)
                .size(10)
                .build();

        ProductDocument doc1 = ProductDocument.builder().id(100L).name("P100").build();
        Page<ProductDocument> page = new PageImpl<>(List.of(doc1), PageRequest.of(0, 10), 25);

        ProductDto.ProductSummary summary1 = ProductDto.ProductSummary.builder().id(100L).name("P100").build();

        when(productSearchOperations.findNewProducts(any())).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(doc1)).thenReturn(summary1);

        // when
        ProductResponse.GetProductList response = service.getNewProductList(request);

        // then
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productSearchOperations).findNewProducts(pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        assertThat(response.getItems()).containsExactly(summary1);
        assertThat(response.getPagination().getCurrentPage()).isEqualTo(1);
        assertThat(response.getPagination().getPerPage()).isEqualTo(10);
        assertThat(response.getPagination().getTotalItems()).isEqualTo(25);
        assertThat(response.getPagination().getTotalPages()).isEqualTo(3);
    }

    @Test
    @DisplayName("최신 상품 목록: 빈 페이지 — perPage는 요청 사이즈 유지, currentPage 1")
    void getNewProductList_빈_페이지() {
        // given
        PaginationDto.PaginationRequest request = PaginationDto.PaginationRequest.builder()
                .page(1)
                .size(10)
                .build();

        Page<ProductDocument> page = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);
        when(productSearchOperations.findNewProducts(any())).thenReturn(page);

        // when
        ProductResponse.GetProductList response = service.getNewProductList(request);

        // then
        assertThat(response.getItems()).isEmpty();
        assertThat(response.getPagination().getCurrentPage()).isEqualTo(1);
        assertThat(response.getPagination().getPerPage()).isEqualTo(10);
        assertThat(response.getPagination().getTotalItems()).isZero();
        assertThat(response.getPagination().getTotalPages()).isZero();
    }
}