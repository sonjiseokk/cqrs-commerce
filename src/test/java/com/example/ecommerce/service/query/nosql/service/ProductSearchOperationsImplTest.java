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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductSearchOperationsImplTest {
    @Mock
    private MongoTemplate mongoTemplate;
    @InjectMocks
    private ProductSearchOperationsImpl operations;

    @Test
    @DisplayName("최신 상품은 활성 상태만 생성일과 ID 역순으로 제한 조회한다")
    void findLatestProducts_sortsActiveProductsByCreatedAt() {
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of());

        operations.findLatestProducts(5);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class));
        Query query = queryCaptor.getValue();

        assertThat(query.getQueryObject()).isEqualTo(new Document("status", "ACTIVE"));
        assertThat(query.getSortObject())
                .isEqualTo(new Document("createdAt", -1).append("id", -1));
        assertThat(query.getLimit()).isEqualTo(5);
    }

    @Test
    @DisplayName("인기 상품은 활성 상태이면서 리뷰가 있는 상품만 리뷰 수 순으로 조회한다")
    void findPopularProducts_filtersProductsWithoutReviews() {
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of());

        operations.findPopularProducts(5);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class));
        Query query = queryCaptor.getValue();

        assertThat(query.getQueryObject())
                .isEqualTo(new Document("status", "ACTIVE")
                        .append("rating.count", new Document("$gt", 0)));
        assertThat(query.getSortObject())
                .isEqualTo(new Document("rating.count", -1)
                        .append("rating.average", -1)
                        .append("id", -1));
        assertThat(query.getLimit()).isEqualTo(5);
    }

    @Test
    @DisplayName("카테고리 상품은 활성 상태와 모든 하위 카테고리 ID로 페이지 조회한다")
    void findProductsByCategoryIds_filtersAndPaginatesProducts() {
        PageRequest pageable = PageRequest.of(1, 3, Sort.by(Sort.Direction.DESC, "createdAt"));
        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class))).thenReturn(4L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of());

        Page<ProductDocument> result = operations.findProductsByCategoryIds(List.of(1L, 2L), pageable);

        ArgumentCaptor<Query> findQueryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(findQueryCaptor.capture(), eq(ProductDocument.class));
        Query query = findQueryCaptor.getValue();

        assertThat(query.getQueryObject()).isEqualTo(new Document("$and", List.of(
                new Document("status", "ACTIVE"),
                new Document("categories.id", new Document("$in", List.of(1L, 2L)))
        )));
        assertThat(query.getSortObject()).isEqualTo(new Document("createdAt", -1));
        assertThat(query.getSkip()).isEqualTo(3);
        assertThat(query.getLimit()).isEqualTo(3);
        assertThat(result.getTotalElements()).isEqualTo(4);
    }
}
