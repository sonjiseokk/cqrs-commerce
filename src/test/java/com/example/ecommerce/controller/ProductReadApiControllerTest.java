package com.example.ecommerce.controller;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.CategoryRequestMapper;
import com.example.ecommerce.controller.mapper.ProductRequestMapper;
import com.example.ecommerce.service.command.ProductCommandHandler;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import com.example.ecommerce.service.query.ProductQueryHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductReadApiControllerTest {
    @Test
    @DisplayName("최신 상품 API가 NoSQL 조회 결과를 반환한다")
    void shouldReturnLatestProducts() throws Exception {
        ProductQueryHandler queryHandler = mock(ProductQueryHandler.class);
        MockMvc mockMvc = productMockMvc(queryHandler);
        when(queryHandler.getNewProducts()).thenReturn(List.of(product(1L)));

        mockMvc.perform(get("/api/v1/products/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.message").value("최신 상품 목록을 성공적으로 조회했습니다."));
    }

    @Test
    @DisplayName("인기 상품 API가 NoSQL 조회 결과를 반환한다")
    void shouldReturnPopularProducts() throws Exception {
        ProductQueryHandler queryHandler = mock(ProductQueryHandler.class);
        MockMvc mockMvc = productMockMvc(queryHandler);
        when(queryHandler.getPopularProducts()).thenReturn(List.of(product(2L)));

        mockMvc.perform(get("/api/v1/products/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(2))
                .andExpect(jsonPath("$.message").value("인기 상품 목록을 성공적으로 조회했습니다."));
    }

    @Test
    @DisplayName("카테고리별 상품 API가 페이징된 NoSQL 조회 결과를 반환한다")
    void shouldReturnProductsByCategory() throws Exception {
        CategoryQueryHandler queryHandler = mock(CategoryQueryHandler.class);
        CategoryRequestMapper requestMapper = mock(CategoryRequestMapper.class);
        CategoryController controller = new CategoryController(queryHandler, requestMapper);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(7L)
                .includeSubCategories(true)
                .request(PaginationDto.PaginationRequest.builder().build())
                .build();
        ProductResponse.CategoryProducts response = ProductResponse.CategoryProducts.builder()
                .category(CategoryDto.Detail.builder().id(7L).name("가구").build())
                .items(List.of(product(3L)))
                .pagination(PaginationDto.PaginationInfo.builder()
                        .totalItems(1)
                        .totalPages(1)
                        .currentPage(1)
                        .perPage(10)
                        .build())
                .build();
        when(requestMapper.toCategoryProducts(eq(7L), eq(true), any()))
                .thenReturn(query);
        when(queryHandler.getCategoryProducts(query)).thenReturn(response);

        mockMvc.perform(get("/api/v1/categories/7/products")
                        .param("page", "1")
                        .param("size", "10")
                        .param("includeSubcategories", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.category.id").value(7))
                .andExpect(jsonPath("$.data.items[0].id").value(3))
                .andExpect(jsonPath("$.data.pagination.currentPage").value(1));
    }

    private MockMvc productMockMvc(ProductQueryHandler queryHandler) {
        ProductController controller = new ProductController(
                queryHandler,
                mock(ProductCommandHandler.class),
                mock(ProductRequestMapper.class));
        return MockMvcBuilders.standaloneSetup(controller).build();
    }

    private ProductDto.ProductSummary product(Long id) {
        return ProductDto.ProductSummary.builder()
                .id(id)
                .name("product-" + id)
                .build();
    }
}
