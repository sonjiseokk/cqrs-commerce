package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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

    @Test
    void 최신_상품은_판매중인_상품을_등록일_내림차순으로_제한해_조회한다() {
        // Given
        ProductSearchOperationsImpl operations = new ProductSearchOperationsImpl(mongoTemplate);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        // When
        operations.findNewProducts(5);

        // Then
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = queryCaptor.getValue();
        assertThat(query.getQueryObject()).containsEntry("status", "ACTIVE");
        assertThat(query.getSortObject()).containsEntry("createdAt", -1);
        assertThat(query.getLimit()).isEqualTo(5);
    }

    @Test
    void 인기_상품은_판매중인_상품을_리뷰수_내림차순으로_제한해_조회한다() {
        // Given
        ProductSearchOperationsImpl operations = new ProductSearchOperationsImpl(mongoTemplate);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        // When
        operations.findPopularProducts(5);

        // Then
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = queryCaptor.getValue();
        assertThat(query.getQueryObject()).containsEntry("status", "ACTIVE");
        assertThat(query.getSortObject()).containsEntry("rating.count", -1);
        assertThat(query.getLimit()).isEqualTo(5);
    }

    @Test
    void 카테고리_상품은_하위_카테고리와_판매상태를_포함해_페이징한다() {
        // Given
        ProductSearchOperationsImpl operations = new ProductSearchOperationsImpl(mongoTemplate);
        PageRequest pageable = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(12L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        // When
        Page<ProductDocument> result = operations.findByCategoryIds(List.of(10L, 11L, 12L), pageable);

        // Then
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = queryCaptor.getValue();
        assertThat(query.getQueryObject().toJson())
                .contains("\"categories.id\"", "\"$in\"", "10", "11", "12", "\"status\": \"ACTIVE\"");
        assertThat(query.getSkip()).isEqualTo(10);
        assertThat(query.getLimit()).isEqualTo(10);
        assertThat(result.getTotalElements()).isEqualTo(12);
    }
}
