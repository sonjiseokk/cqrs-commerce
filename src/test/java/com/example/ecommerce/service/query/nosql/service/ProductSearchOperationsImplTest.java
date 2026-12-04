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

    private ProductSearchOperationsImpl operations;

    @BeforeEach
    void setUp() {
        operations = new ProductSearchOperationsImpl(mongoTemplate);
        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(ProductDocument.builder().id(1L).status("ACTIVE").build()));
    }

    @Test
    void latestProductsUseMongoCreatedAtAndIdSort() {
        Page<ProductDocument> result = operations.findLatestProducts(PageRequest.of(0, 10));

        Query query = capturedFindQuery();
        assertThat(query.getQueryObject()).containsEntry("status", "ACTIVE");
        assertThat(query.getSortObject())
                .containsEntry("createdAt", -1)
                .containsEntry("_id", -1);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void popularProductsUseReviewCountAverageAndIdSort() {
        operations.findPopularProducts(PageRequest.of(0, 10));

        Document sort = capturedFindQuery().getSortObject();
        assertThat(sort.keySet()).containsExactly("rating.count", "rating.average", "_id");
        assertThat(sort.values()).containsExactly(-1, -1, -1);
    }

    @Test
    void categoryProductsFilterNestedCategoryIdsInMongo() {
        operations.findProductsByCategoryIds(List.of(10L, 11L), PageRequest.of(0, 10));

        Document criteria = capturedFindQuery().getQueryObject();
        assertThat(criteria.toJson())
                .contains("categories._id")
                .contains("$in")
                .contains("10")
                .contains("11")
                .contains("ACTIVE");
    }

    private Query capturedFindQuery() {
        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDocument.class), eq("products"));
        return captor.getValue();
    }
}
