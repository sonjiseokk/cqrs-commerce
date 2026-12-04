package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductSearchOperationsImplTest {
    @Mock
    private MongoTemplate mongoTemplate;
    @InjectMocks
    private ProductSearchOperationsImpl productSearchOperations;

    @Test
    @DisplayName("최신 상품은 생성일과 ID 역순으로 제한 조회한다")
    void shouldFindLatestProductsInDeterministicOrder() {
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        when(mongoTemplate.find(
                queryCaptor.capture(), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        productSearchOperations.findLatestProducts(5);

        Query query = queryCaptor.getValue();
        assertThat(query.getLimit()).isEqualTo(5);
        assertThat(query.getSortObject())
                .isEqualTo(new Document("createdAt", -1).append("id", -1));
    }

    @Test
    @DisplayName("인기 상품은 리뷰가 있는 상품만 리뷰 수와 ID 역순으로 제한 조회한다")
    void shouldFindPopularProductsByReviewCount() {
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        when(mongoTemplate.find(
                queryCaptor.capture(), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        productSearchOperations.findPopularProducts(5);

        Query query = queryCaptor.getValue();
        assertThat(query.getLimit()).isEqualTo(5);
        assertThat(query.getQueryObject().toJson())
                .contains("\"rating.count\"")
                .contains("\"$gt\"");
        assertThat(query.getSortObject())
                .isEqualTo(new Document("rating.count", -1).append("id", -1));
    }

    @Test
    @DisplayName("카테고리와 하위 카테고리 ID를 포함해 페이지 조회한다")
    void shouldFindProductsByAllRequestedCategoryIds() {
        PageRequest pageable = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        ArgumentCaptor<Query> countQueryCaptor = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Query> findQueryCaptor = ArgumentCaptor.forClass(Query.class);
        when(mongoTemplate.count(
                countQueryCaptor.capture(), eq(ProductDocument.class), eq("products")))
                .thenReturn(12L);
        when(mongoTemplate.find(
                findQueryCaptor.capture(), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        Page<ProductDocument> result = productSearchOperations.findProductsByCategoryIds(
                List.of(1L, 2L, 3L), pageable);

        assertThat(countQueryCaptor.getValue().getQueryObject().toJson())
                .contains("\"categories.id\"")
                .contains("\"$in\"")
                .contains("1", "2", "3");
        assertThat(findQueryCaptor.getValue().getSkip()).isEqualTo(10);
        assertThat(findQueryCaptor.getValue().getLimit()).isEqualTo(10);
        assertThat(findQueryCaptor.getValue().getSortObject())
                .isEqualTo(new Document("createdAt", -1));
        assertThat(result.getTotalElements()).isEqualTo(12);
        verify(mongoTemplate).find(
                findQueryCaptor.getValue(), ProductDocument.class, "products");
    }
}
