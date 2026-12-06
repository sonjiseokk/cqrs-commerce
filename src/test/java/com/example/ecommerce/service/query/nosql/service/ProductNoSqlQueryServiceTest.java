package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProductNoSqlQueryService}의 NoSQL 전용 조회 메서드 단위 테스트.
 * <p>
 * 대상 메서드:
 * <ul>
 *   <li>{@code getPopularProducts(PaginationRequest)}</li>
 *   <li>{@code getLatestProducts(PaginationRequest)}</li>
 *   <li>{@code getProductsByCategory(Long, PaginationRequest)}</li>
 * </ul>
 * Spring 컨텍스트 없이 순수 Mockito로 동작한다.
 * {@link ProductNoSqlMapper}는 의존성이 없는 단순 클래스이므로 실제 인스턴스를 사용해 매핑 결과까지 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class ProductNoSqlQueryServiceTest {

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 1, 1, 0, 0, 0);
    private static final Long CATEGORY_ID = 42L;

    @Mock
    private ProductDocumentOperations productDocumentOperations;

    @Mock
    private SellerDocumentRepository sellerDocumentRepository;

    @Mock
    private BrandDocumentRepository brandDocumentRepository;

    @Mock
    private ProductSearchOperations productSearchOperations;

    // 의존성이 없는 단순 클래스이므로 실제 인스턴스로 매핑까지 검증한다.
    private final ProductNoSqlMapper productNoSqlMapper = new ProductNoSqlMapper();

    private ProductNoSqlQueryService sut;

    @BeforeEach
    void setUp() {
        // 생성자 주입(@RequiredArgsConstructor) 방식과 동일하게 mock을 주입한다.
        sut = new ProductNoSqlQueryService(
                productDocumentOperations,
                sellerDocumentRepository,
                productNoSqlMapper,
                brandDocumentRepository,
                productSearchOperations);
    }

    // ------------------------------------------------------------------
    // getPopularProducts(PaginationRequest)
    // ------------------------------------------------------------------

    @Test
    void getPopularProducts_delegatesToFindPopularProductsWithConvertedPageableAndAssemblesMappedItems() {
        // given: page=2, size=5 (toPageable 시 pageNumber=1, sort=createdAt DESC)
        PaginationDto.PaginationRequest pagination = paginationRequest(2, 5);
        ProductDocument doc1 = sampleDocument(1L, "product-1");
        ProductDocument doc2 = sampleDocument(2L, "product-2");
        long total = 23L;

        when(productSearchOperations.findPopularProducts(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc1, doc2), PageRequest.of(1, 5), total));

        // when
        ProductResponse.GetProductList result = sut.getPopularProducts(pagination);

        // then: 위임된 Pageable은 pagination.toPageable() 결과와 일치한다
        Pageable delegated = captureDelegatedPageableForPopular();
        assertThat(delegated.getPageNumber()).isEqualTo(1);
        assertThat(delegated.getPageSize()).isEqualTo(5);
        assertThat(delegated.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));

        // then: 다른 NoSQL 조회 메서드로는 위임되지 않는다
        verify(productSearchOperations, never()).findLatestProducts(any(Pageable.class));
        verify(productSearchOperations, never()).findProductsByCategory(anyLong(), any(Pageable.class));

        // then: items는 mapper(toProductSummaryDto) 매핑 결과와 일치한다
        assertThat(result.getItems()).hasSize(2);
        assertMappedSummary(result.getItems().get(0), 1L, "product-1");
        assertMappedSummary(result.getItems().get(1), 2L, "product-2");

        // then: pagination 조립 (totalItems=totalElements, totalPages, currentPage=number+1, perPage=numberOfElements)
        assertThat(result.getPagination().getTotalItems()).isEqualTo(23);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(5);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(2);
        assertThat(result.getPagination().getPerPage()).isEqualTo(2);
    }

    @Test
    void getPopularProducts_returnsEmptyItemsAndZeroPaginationWhenPageIsEmpty() {
        // given: 빈 페이지 (total=0, content 비어있음)
        PaginationDto.PaginationRequest pagination = paginationRequest(1, 10);

        when(productSearchOperations.findPopularProducts(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0L));

        // when
        ProductResponse.GetProductList result = sut.getPopularProducts(pagination);

        // then: items는 빈 리스트, pagination은 0 계열 값
        assertThat(result.getItems()).isEmpty();
        assertThat(result.getPagination().getTotalItems()).isZero();
        assertThat(result.getPagination().getTotalPages()).isZero();
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(1);
        // perPage는 getNumberOfElements()(=content.size())이므로 빈 페이지면 0이다
        assertThat(result.getPagination().getPerPage()).isZero();
    }

    // ------------------------------------------------------------------
    // getLatestProducts(PaginationRequest)
    // ------------------------------------------------------------------

    @Test
    void getLatestProducts_delegatesToFindLatestProductsWithConvertedPageableAndAssemblesMappedItems() {
        // given: page=1, size=10
        PaginationDto.PaginationRequest pagination = paginationRequest(1, 10);
        ProductDocument doc1 = sampleDocument(11L, "latest-1");
        ProductDocument doc2 = sampleDocument(12L, "latest-2");
        long total = 12L;

        when(productSearchOperations.findLatestProducts(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc1, doc2), PageRequest.of(0, 10), total));

        // when
        ProductResponse.GetProductList result = sut.getLatestProducts(pagination);

        // then: 위임된 Pageable 정확성
        Pageable delegated = captureDelegatedPageableForLatest();
        assertThat(delegated.getPageNumber()).isZero();
        assertThat(delegated.getPageSize()).isEqualTo(10);
        assertThat(delegated.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));

        // then: 다른 NoSQL 조회 메서드로는 위임되지 않는다
        verify(productSearchOperations, never()).findPopularProducts(any(Pageable.class));
        verify(productSearchOperations, never()).findProductsByCategory(anyLong(), any(Pageable.class));

        // then: items 매핑
        assertThat(result.getItems()).hasSize(2);
        assertMappedSummary(result.getItems().get(0), 11L, "latest-1");
        assertMappedSummary(result.getItems().get(1), 12L, "latest-2");

        // then: pagination 조립
        assertThat(result.getPagination().getTotalItems()).isEqualTo(12);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(2);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(1);
        assertThat(result.getPagination().getPerPage()).isEqualTo(2);
    }

    // ------------------------------------------------------------------
    // getProductsByCategory(Long, PaginationRequest)
    // ------------------------------------------------------------------

    @Test
    void getProductsByCategory_passesCategoryIdAndDelegatesToFindProductsByCategoryWithConvertedPageable() {
        // given: page=3, size=7
        PaginationDto.PaginationRequest pagination = paginationRequest(3, 7);
        ProductDocument doc1 = sampleDocument(21L, "category-1");
        ProductDocument doc2 = sampleDocument(22L, "category-2");
        long total = 15L;

        when(productSearchOperations.findProductsByCategory(eq(CATEGORY_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc1, doc2), PageRequest.of(2, 7), total));

        // when
        ProductResponse.GetProductList result = sut.getProductsByCategory(CATEGORY_ID, pagination);

        // then: categoryId가 operations 호출에 정확히 전달되고, Pageable도 변환값과 일치한다
        ArgumentCaptor<Long> categoryIdCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productSearchOperations).findProductsByCategory(categoryIdCaptor.capture(), pageableCaptor.capture());
        assertThat(categoryIdCaptor.getValue()).isEqualTo(CATEGORY_ID);

        Pageable delegated = pageableCaptor.getValue();
        assertThat(delegated.getPageNumber()).isEqualTo(2);
        assertThat(delegated.getPageSize()).isEqualTo(7);
        assertThat(delegated.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));

        // then: 다른 NoSQL 조회 메서드로는 위임되지 않는다
        verify(productSearchOperations, never()).findPopularProducts(any(Pageable.class));
        verify(productSearchOperations, never()).findLatestProducts(any(Pageable.class));

        // then: items 매핑
        assertThat(result.getItems()).hasSize(2);
        assertMappedSummary(result.getItems().get(0), 21L, "category-1");
        assertMappedSummary(result.getItems().get(1), 22L, "category-2");

        // then: pagination 조립
        assertThat(result.getPagination().getTotalItems()).isEqualTo(15);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(3);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(3);
        assertThat(result.getPagination().getPerPage()).isEqualTo(2);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    /**
     * findPopularProducts에 실제로 전달된 Pageable을 캡처해 반환한다.
     */
    private Pageable captureDelegatedPageableForPopular() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(productSearchOperations).findPopularProducts(captor.capture());
        return captor.getValue();
    }

    /**
     * findLatestProducts에 실제로 전달된 Pageable을 캡처해 반환한다.
     */
    private Pageable captureDelegatedPageableForLatest() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(productSearchOperations).findLatestProducts(captor.capture());
        return captor.getValue();
    }

    /**
     * sort 기본값(created_at:desc -> createdAt DESC)이 적용된 PaginationRequest를 만든다.
     */
    private PaginationDto.PaginationRequest paginationRequest(int page, int size) {
        return PaginationDto.PaginationRequest.builder()
                .page(page)
                .size(size)
                .sort("created_at:desc")
                .build();
    }

    /**
     * 주요 필드가 채워진 상품 문서를 만든다.
     */
    private ProductDocument sampleDocument(Long id, String name) {
        return ProductDocument.builder()
                .id(id)
                .name(name)
                .slug("slug-" + id)
                .shortDescription("short-desc-" + id)
                .status("ACTIVE")
                .createdAt(CREATED_AT)
                .seller(ProductDocument.SellerInfo.builder()
                        .id(10L)
                        .name("seller-" + id)
                        .build())
                .brand(ProductDocument.BrandInfo.builder()
                        .id(20L)
                        .name("brand-" + id)
                        .build())
                .price(ProductDocument.PriceInfo.builder()
                        .basePrice(new BigDecimal("10000"))
                        .salePrice(new BigDecimal("9000"))
                        .currency("KRW")
                        .build())
                .rating(ProductDocument.RatingSummary.builder()
                        .average(4.5)
                        .count(12)
                        .build())
                .build();
    }

    /**
     * mapper(toProductSummaryDto) 매핑 결과를 주요 필드 기준으로 검증한다.
     */
    private void assertMappedSummary(ProductDto.ProductSummary summary, Long id, String name) {
        assertThat(summary.getId()).isEqualTo(id);
        assertThat(summary.getName()).isEqualTo(name);
        assertThat(summary.getSlug()).isEqualTo("slug-" + id);
        assertThat(summary.getShortDescription()).isEqualTo("short-desc-" + id);
        assertThat(summary.getStatus()).isEqualTo("ACTIVE");
        assertThat(summary.isInStock()).isTrue();
        assertThat(summary.getBasePrice()).isEqualByComparingTo(new BigDecimal("10000"));
        assertThat(summary.getSalePrice()).isEqualByComparingTo(new BigDecimal("9000"));
        assertThat(summary.getCurrency()).isEqualTo("KRW");
        assertThat(summary.getRating()).isEqualTo(4.5);
        assertThat(summary.getReviewCount()).isEqualTo(12);
        assertThat(summary.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(summary.getSeller()).isNotNull();
        assertThat(summary.getSeller().getId()).isEqualTo(10L);
        assertThat(summary.getSeller().getName()).isEqualTo("seller-" + id);
        assertThat(summary.getBrand()).isNotNull();
        assertThat(summary.getBrand().getId()).isEqualTo(20L);
        assertThat(summary.getBrand().getName()).isEqualTo("brand-" + id);
    }
}
