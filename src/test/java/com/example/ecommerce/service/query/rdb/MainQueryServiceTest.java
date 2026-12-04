package com.example.ecommerce.service.query.rdb;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.repository.CategoryQueryRepository;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MainQueryServiceTest {

    @Mock
    private ProductNoSqlQueryService productNoSqlQueryService;
    @Mock
    private CategoryQueryRepository categoryQueryRepository;

    @InjectMocks
    private MainQueryService service;

    @Test
    void 메인_조회는_NoSQL의_최신_인기_상품과_기존_카테고리_집계를_조합한다() {
        // Given
        ProductDto.ProductSummary latest = ProductDto.ProductSummary.builder().id(1L).build();
        ProductDto.ProductSummary popular = ProductDto.ProductSummary.builder().id(2L).build();
        CategoryDto.FeaturedCategory category = CategoryDto.FeaturedCategory.builder().id(3L).build();
        when(productNoSqlQueryService.getNewProducts()).thenReturn(List.of(latest));
        when(productNoSqlQueryService.getPopularProducts()).thenReturn(List.of(popular));
        when(categoryQueryRepository.getFeaturedCategories()).thenReturn(List.of(category));

        // When
        ProductResponse.MainPage response = service.main();

        // Then
        assertThat(response.getNewProducts()).containsExactly(latest);
        assertThat(response.getPopularProducts()).containsExactly(popular);
        assertThat(response.getFeaturedCategories()).containsExactly(category);
    }
}
