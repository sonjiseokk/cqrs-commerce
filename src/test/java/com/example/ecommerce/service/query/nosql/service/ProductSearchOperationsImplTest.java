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
    @DisplayName("최신 상품은 생성일과 ID 내림차순으로 제한 조회한다")
    void shouldFindLatestProductsWithStableSort() {
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        productSearchOperations.findLatestProducts(5);

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = captor.getValue();
        assertThat(query.getLimit()).isEqualTo(5);
        assertThat(query.getSortObject()).containsEntry("createdAt", -1).containsEntry("id", -1);
        assertThat(query.getQueryObject().toJson()).contains("status", "$ne", "DELETED");
    }

    @Test
    @DisplayName("인기 상품은 리뷰 수, 평점, ID 내림차순으로 조회한다")
    void shouldFindPopularProductsByReviewCount() {
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of());

        productSearchOperations.findPopularProducts(5);

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ProductDocument.class), eq("products"));
        Query query = captor.getValue();
        assertThat(query.getLimit()).isEqualTo(5);
        assertThat(query.getSortObject())
                .containsEntry("rating.count", -1)
                .containsEntry("rating.average", -1)
                .containsEntry("id", -1);
        assertThat(query.getQueryObject().toJson()).contains("rating.count", "$gt", "DELETED");
    }

    @Test
    @DisplayName("카테고리 필터는 ProductDocument의 중첩 카테고리 ID를 사용한다")
    void shouldSearchByNestedCategoryIdWithoutRemovingPagination() {
        ProductQuery.ListProducts query = ProductQuery.ListProducts.builder()
                .category(List.of(7L))
                .pagination(PaginationDto.PaginationRequest.builder()
                        .page(2)
                        .size(3)
                        .sort("created_at:desc")
                        .build())
                .build();
        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(4L);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), eq("products")))
                .thenReturn(List.of(ProductDocument.builder().id(7L).build()));

        Page<ProductDocument> result = productSearchOperations.searchProductsByConditions(query);

        ArgumentCaptor<Query> findQueryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(findQueryCaptor.capture(), eq(ProductDocument.class), eq("products"));
        Query findQuery = findQueryCaptor.getValue();
        assertThat(findQuery.getQueryObject().toJson()).contains("categories.id", "$in", "7");
        assertThat(findQuery.getSkip()).isEqualTo(3);
        assertThat(findQuery.getLimit()).isEqualTo(3);
        assertThat(result.getTotalElements()).isEqualTo(4);
    }
}
