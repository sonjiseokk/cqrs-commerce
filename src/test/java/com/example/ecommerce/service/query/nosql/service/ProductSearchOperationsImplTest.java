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
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
    @DisplayName("최신 상품은 삭제 상품을 제외하고 생성일과 ID 역순으로 조회한다")
    void shouldQueryLatestVisibleProducts() {
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        productSearchOperations.findLatestProducts(10);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = queryCaptor.getValue();
        assertThat(query.getQueryObject()).isEqualTo(new Document("status", new Document("$ne", "DELETED")));
        assertThat(query.getSortObject()).containsEntry("createdAt", -1).containsEntry("id", -1);
        assertThat(query.getLimit()).isEqualTo(10);
    }

    @Test
    @DisplayName("인기 상품은 리뷰 수와 평균 평점 순으로 조회한다")
    void shouldQueryPopularProductsByRating() {
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        productSearchOperations.findPopularProducts(5);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        assertThat(queryCaptor.getValue().getSortObject())
                .containsEntry("rating.count", -1)
                .containsEntry("rating.average", -1)
                .containsEntry("id", -1);
    }

    @Test
    @DisplayName("카테고리 ID로 MongoDB 상품 문서를 페이지 조회한다")
    void shouldQueryProductsByNestedCategoryId() {
        PageRequest pageable = PageRequest.of(0, 10);
        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(12L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(ProductDocument.builder().id(1L).build()));

        Page<ProductDocument> result = productSearchOperations.findProductsByCategory(42L, pageable);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        assertThat(queryCaptor.getValue().getQueryObject())
                .containsEntry("categories.id", 42L)
                .containsEntry("status", new Document("$ne", "DELETED"));
        assertThat(result.getTotalElements()).isEqualTo(12);
        assertThat(result.getContent()).hasSize(1);
    }
}
