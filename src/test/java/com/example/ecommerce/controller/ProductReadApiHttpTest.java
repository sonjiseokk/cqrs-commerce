package com.example.ecommerce.controller;

import com.example.ecommerce.config.JacksonConfig;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.CategoryRequestMapper;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import com.example.ecommerce.service.query.rdb.MainQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = ProductReadApiHttpTest.ApiApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class ProductReadApiHttpTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private MainQueryService mainQueryService;
    @Autowired
    private CategoryRequestMapper categoryRequestMapper;
    @Autowired
    private ProductNoSqlQueryService productNoSqlQueryService;

    @Test
    void 메인_API는_NoSQL_최신_인기_상품을_응답한다() {
        // Given
        ProductResponse.MainPage mainPage = ProductResponse.MainPage.builder()
                .newProducts(List.of(ProductDto.ProductSummary.builder().id(101L).build()))
                .popularProducts(List.of(ProductDto.ProductSummary.builder().id(202L).build()))
                .featuredCategories(List.of())
                .build();
        when(mainQueryService.main()).thenReturn(mainPage);

        // When
        ResponseEntity<String> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/api/v1/main",
                String.class
        );

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody())
                .contains("\"new_products\":[{\"id\":101")
                .contains("\"popular_products\":[{\"id\":202");
    }

    @Test
    void 카테고리_API는_NoSQL_카테고리_상품을_응답한다() {
        // Given
        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(10L)
                .includeSubCategories(true)
                .request(PaginationDto.PaginationRequest.builder().build())
                .build();
        ProductResponse.CategoryProducts categoryProducts = ProductResponse.CategoryProducts.builder()
                .category(CategoryDto.Detail.builder().id(10L).build())
                .items(List.of(ProductDto.ProductSummary.builder().id(303L).build()))
                .pagination(PaginationDto.PaginationInfo.builder()
                        .totalItems(1)
                        .totalPages(1)
                        .currentPage(1)
                        .perPage(10)
                        .build())
                .build();
        when(categoryRequestMapper.toCategoryProducts(eq(10L), eq(true), any())).thenReturn(query);
        when(productNoSqlQueryService.getCategoryProducts(query)).thenReturn(categoryProducts);

        // When
        ResponseEntity<String> response = restTemplate.getForEntity(
                "http://localhost:" + port
                        + "/api/v1/categories/10/products?page=1&size=10&includeSubcategories=true",
                String.class
        );

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody())
                .contains("\"category\":{\"id\":10")
                .contains("\"items\":[{\"id\":303")
                .contains("\"per_page\":10");
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            JpaRepositoriesAutoConfiguration.class,
            MongoAutoConfiguration.class,
            MongoDataAutoConfiguration.class,
            MongoRepositoriesAutoConfiguration.class
    })
    @Import({MainController.class, CategoryController.class, JacksonConfig.class})
    static class ApiApplication {

        @Bean
        MainQueryService mainQueryService() {
            return mock(MainQueryService.class);
        }

        @Bean
        CategoryQueryHandler categoryQueryHandler() {
            return mock(CategoryQueryHandler.class);
        }

        @Bean
        CategoryRequestMapper categoryRequestMapper() {
            return mock(CategoryRequestMapper.class);
        }

        @Bean
        ProductNoSqlQueryService productNoSqlQueryService() {
            return mock(ProductNoSqlQueryService.class);
        }
    }
}
