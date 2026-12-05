package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProductSearchOperationsImpl 단위 테스트")
class ProductSearchOperationsImplTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private ProductSearchOperationsImpl productSearchOperationsImpl;

    private ProductDocument createProductDocument(Long id) {
        return ProductDocument.builder()
                .id(id)
                .name("상품" + id)
                .status("ACTIVE")
                .build();
    }

    @Test
    @DisplayName("findNewProducts - status != DELETED 조건과 createdAt/_id 내림차순 정렬, limit 을 적용한다")
    void findNewProducts_buildsExpectedQuery() {
        ProductDocument doc = createProductDocument(1L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(doc));

        List<ProductDocument> result = productSearchOperationsImpl.findNewProducts(5);

        assertThat(result).containsExactly(doc);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = queryCaptor.getValue();

        assertThat(query.getQueryObject().containsKey("status")).isTrue();
        assertThat(query.getQueryObject().toString()).contains("$ne").contains("DELETED");
        assertThat(query.getSortObject())
                .containsEntry("createdAt", -1)
                .containsEntry("_id", -1);
        assertThat(query.getLimit()).isEqualTo(5);
    }

    @Test
    @DisplayName("findPopularProducts - rating.count > 0 조건과 rating.count/_id 내림차순 정렬, limit 을 적용한다")
    void findPopularProducts_buildsExpectedQuery() {
        ProductDocument doc = createProductDocument(2L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(doc));

        List<ProductDocument> result = productSearchOperationsImpl.findPopularProducts(5);

        assertThat(result).containsExactly(doc);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = queryCaptor.getValue();

        assertThat(query.getQueryObject().containsKey("rating.count")).isTrue();
        assertThat(query.getQueryObject().toString()).contains("$gt");
        assertThat(query.getSortObject())
                .containsEntry("rating.count", -1)
                .containsEntry("_id", -1);
        assertThat(query.getLimit()).isEqualTo(5);
    }

    @Test
    @DisplayName("searchProductsByCategoryIds - find 쿼리는 pageable 의 skip/limit 을 유지하고 count 는 별도 쿼리로 수행된다")
    void searchProductsByCategoryIds_findQueryKeepsPagingAndCountUsesSeparateQuery() {
        Pageable pageable = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        ProductDocument doc1 = createProductDocument(1L);
        ProductDocument doc2 = createProductDocument(2L);

        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(25L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(doc1, doc2));

        Page<ProductDocument> result =
                productSearchOperationsImpl.searchProductsByCategoryIds(List.of(1L, 2L), pageable);

        ArgumentCaptor<Query> countCaptor = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Query> findCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).count(countCaptor.capture(), eq(ProductDocument.class), eq("products"));
        verify(mongoTemplate).find(findCaptor.capture(), eq(ProductDocument.class), eq("products"));

        // find 쿼리는 pageable 의 skip=10, limit=10 을 유지해야 한다 (Query mutation 버그 회귀 방지)
        Query findQuery = findCaptor.getValue();
        assertThat(findQuery.getSkip()).isEqualTo(10);
        assertThat(findQuery.getLimit()).isEqualTo(10);

        // count 쿼리는 페이징이 적용되지 않은 별도 Query 인스턴스여야 한다
        Query countQuery = countCaptor.getValue();
        assertThat(countQuery).isNotSameAs(findQuery);
        assertThat(countQuery.getSkip()).isNotEqualTo(10);
        assertThat(countQuery.getLimit()).isNotEqualTo(10);

        assertThat(result.getContent()).containsExactly(doc1, doc2);
        assertThat(result.getTotalElements()).isEqualTo(25L);
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(10);
    }

    @Test
    @DisplayName("searchProductsByCategoryIds - categories.id $in + status $ne DELETED 조건과 price 정렬 매핑을 적용한다")
    void searchProductsByCategoryIds_buildsExpectedCriteriaAndSort() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price"));

        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(0L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        productSearchOperationsImpl.searchProductsByCategoryIds(List.of(11L, 12L, 1L), pageable);

        ArgumentCaptor<Query> findCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(findCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query findQuery = findCaptor.getValue();

        String queryObjectAsString = findQuery.getQueryObject().toString();
        assertThat(queryObjectAsString).contains("categories.id").contains("$in");
        assertThat(queryObjectAsString).contains("status").contains("$ne").contains("DELETED");

        // price 정렬은 price.basePrice 로 매핑되고 _id tie-break 이 추가된다
        assertThat(findQuery.getSortObject())
                .containsEntry("price.basePrice", -1)
                .containsEntry("_id", -1)
                .doesNotContainKey("price");
    }

    @Test
    @DisplayName("searchProductsByCategoryIds - 지원하지 않는 정렬 필드는 IllegalArgumentException 을 던진다")
    void searchProductsByCategoryIds_unsupportedSortField_throwsException() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "unknownField"));

        assertThatThrownBy(() -> productSearchOperationsImpl.searchProductsByCategoryIds(List.of(1L), pageable))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknownField");

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    @DisplayName("searchProductsByConditions - find 시점에 pageable 의 skip/limit 이 유지된다 (Query mutation 회귀 방지)")
    void searchProductsByConditions_findQueryKeepsPaging() {
        PaginationDto.PaginationRequest paginationRequest = PaginationDto.PaginationRequest.builder()
                .page(2)
                .size(10)
                .build();
        ProductQuery.ListProducts command = ProductQuery.ListProducts.builder()
                .pagination(paginationRequest)
                .build();

        // find 이후 count 를 위해 query.skip(0).limit(0) 으로 원본 Query 가 변경되므로
        // 캡처가 아닌 호출 시점 스냅샷으로 검증한다.
        long[] findSkipAtCall = new long[1];
        long[] findLimitAtCall = new long[1];
        long[] countSkipAtCall = new long[1];
        long[] countLimitAtCall = new long[1];

        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenAnswer(invocation -> {
                    Query query = invocation.getArgument(0);
                    findSkipAtCall[0] = query.getSkip();
                    findLimitAtCall[0] = query.getLimit();
                    return List.of();
                });
        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenAnswer(invocation -> {
                    Query query = invocation.getArgument(0);
                    countSkipAtCall[0] = query.getSkip();
                    countLimitAtCall[0] = query.getLimit();
                    return 25L;
                });

        productSearchOperationsImpl.searchProductsByConditions(command);

        // find 쿼리는 pageable 의 skip=10, limit=10 을 유지해야 한다
        assertThat(findSkipAtCall[0]).isEqualTo(10L);
        assertThat(findLimitAtCall[0]).isEqualTo(10L);
        // count 쿼리는 skip=0, limit=0 으로 초기화되어 전체 건수를 집계한다
        assertThat(countSkipAtCall[0]).isEqualTo(0L);
        assertThat(countLimitAtCall[0]).isEqualTo(0L);
    }
}
