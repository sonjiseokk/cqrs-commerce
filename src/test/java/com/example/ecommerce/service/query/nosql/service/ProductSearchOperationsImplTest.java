package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProductSearchOperationsImpl} 단위 테스트.
 * Spring 컨텍스트 없이 순수 Mockito로 동작하며, 로컬 MongoDB가 없어도 실행 가능하다.
 */
@ExtendWith(MockitoExtension.class)
class ProductSearchOperationsImplTest {

    @Mock
    private MongoTemplate mongoTemplate;

    private ProductSearchOperationsImpl sut;

    @BeforeEach
    void setUp() {
        // 생성자 주입(@RequiredArgsConstructor) 방식과 동일하게 mock을 주입한다.
        sut = new ProductSearchOperationsImpl(mongoTemplate);
    }

    // ------------------------------------------------------------------
    // findPopularProducts
    // ------------------------------------------------------------------

    @Test
    void findPopularProducts_usesRatingCountConditionAndFixedSort() {
        // given: 사용자 지정 sort(name ASC)가 포함된 pageable
        Pageable pageable = PageRequest.of(1, 10, Sort.by(Sort.Order.asc("name")));
        long total = 42L;
        ProductDocument doc = sampleDocument(1L, "popular product");

        when(mongoTemplate.count(any(Query.class), eq("products"))).thenReturn(total);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(doc));

        // when
        Page<ProductDocument> result = sut.findPopularProducts(pageable);

        // then: 조건은 정확히 rating.count > 0 (플랫 경로가 아닌 도트 경로)
        Query captured = captureFindQuery();
        Document queryObject = captured.getQueryObject();
        assertThat(queryObject.keySet()).containsExactly("rating.count");
        Document condition = queryObject.get("rating.count", Document.class);
        assertThat(condition).isNotNull();
        assertThat(condition.get("$gt")).isEqualTo(0);

        // then: 정렬은 고정값(rating.count DESC -> id DESC)이며 사용자 sort가 침투하지 않는다
        assertFixedSort(captured, "rating.count", "id");

        // then: 페이지네이션 조립
        assertThat(result.getTotalElements()).isEqualTo(total);
        assertThat(result.getContent()).containsExactly(doc);
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(10);
        assertThat(result.getTotalPages()).isEqualTo(5);
        assertThat(result.getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("rating.count"), Sort.Order.desc("id")));
    }

    @Test
    void findPopularProducts_returnsEmptyPageWhenCountIsZero() {
        // given: count = 0
        Pageable pageable = PageRequest.of(0, 20);
        when(mongoTemplate.count(any(Query.class), eq("products"))).thenReturn(0L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        // when
        Page<ProductDocument> result = sut.findPopularProducts(pageable);

        // then: 빈 content의 Page 반환
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasContent()).isFalse();
        assertThat(result.getNumber()).isZero();
        assertThat(result.getSize()).isEqualTo(20);
    }

    // ------------------------------------------------------------------
    // findLatestProducts
    // ------------------------------------------------------------------

    @Test
    void findLatestProducts_hasNoCriteriaAndFixedCreatedAtSort() {
        // given: 사용자 지정 sort(name ASC)가 포함된 pageable
        Pageable pageable = PageRequest.of(0, 5, Sort.by(Sort.Order.asc("name")));
        long total = 3L;
        ProductDocument doc = sampleDocument(2L, "latest product");

        when(mongoTemplate.count(any(Query.class), eq("products"))).thenReturn(total);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(doc));

        // when
        Page<ProductDocument> result = sut.findLatestProducts(pageable);

        // then: 조건 없음 (빈 criteria)
        Query captured = captureFindQuery();
        assertThat(captured.getCriteriaObject()).isNull();
        assertThat(captured.getQueryObject()).isEmpty();

        // then: 정렬은 고정값(createdAt DESC -> id DESC)
        assertFixedSort(captured, "createdAt", "id");

        // then: 페이지네이션 조립
        assertThat(result.getTotalElements()).isEqualTo(total);
        assertThat(result.getContent()).containsExactly(doc);
        assertThat(result.getNumber()).isZero();
        assertThat(result.getSize()).isEqualTo(5);
        assertThat(result.getTotalPages()).isEqualTo(1);
        assertThat(result.getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    // ------------------------------------------------------------------
    // findProductsByCategory
    // ------------------------------------------------------------------

    @Test
    void findProductsByCategory_matchesCategoryIdAndFixedSort() {
        // given: 사용자 지정 sort(name ASC)가 포함된 pageable
        Long categoryId = 42L;
        Pageable pageable = PageRequest.of(2, 10, Sort.by(Sort.Order.asc("name")));
        long total = 7L;
        ProductDocument doc = sampleDocument(3L, "category product");

        when(mongoTemplate.count(any(Query.class), eq("products"))).thenReturn(total);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(doc));

        // when
        Page<ProductDocument> result = sut.findProductsByCategory(categoryId, pageable);

        // then: 조건은 정확히 categories.id == categoryId
        Query captured = captureFindQuery();
        Document queryObject = captured.getQueryObject();
        assertThat(queryObject.keySet()).containsExactly("categories.id");
        assertThat(queryObject.get("categories.id")).isEqualTo(categoryId);

        // then: 정렬은 고정값(createdAt DESC -> id DESC)
        assertFixedSort(captured, "createdAt", "id");

        // then: 페이지네이션 조립
        assertThat(result.getTotalElements()).isEqualTo(total);
        assertThat(result.getContent()).containsExactly(doc);
        assertThat(result.getNumber()).isEqualTo(2);
        assertThat(result.getSize()).isEqualTo(10);
        assertThat(result.getTotalPages()).isEqualTo(1);
        assertThat(result.getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    /**
     * mongoTemplate.find에 실제로 전달된 Query를 캡처해 반환한다.
     * (구현부에서 query.with(pageRequest)가 같은 인스턴스를 변형·반환하므로 sort까지 포함된다.)
     */
    private Query captureFindQuery() {
        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDocument.class), eq("products"));
        return captor.getValue();
    }

    /**
     * sort가 정확히 firstField DESC -> secondField DESC 두 필드 순서임을 검증한다.
     */
    private void assertFixedSort(Query query, String firstField, String secondField) {
        Sort sort = query.getSort();
        assertThat(sort).isNotNull();

        List<Sort.Order> orders = new ArrayList<>();
        sort.forEach(orders::add);

        assertThat(orders).hasSize(2);
        assertThat(orders.get(0).getProperty()).isEqualTo(firstField);
        assertThat(orders.get(0).getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(orders.get(1).getProperty()).isEqualTo(secondField);
        assertThat(orders.get(1).getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    private ProductDocument sampleDocument(Long id, String name) {
        return ProductDocument.builder()
                .id(id)
                .name(name)
                .status("ACTIVE")
                .createdAt(LocalDateTime.of(2026, 1, 1, 0, 0, 0))
                .build();
    }
}
