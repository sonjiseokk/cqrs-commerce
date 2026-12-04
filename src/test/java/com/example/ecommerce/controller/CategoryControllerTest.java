package com.example.ecommerce.controller;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.CategoryRequestMapper;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import com.example.ecommerce.service.query.nosql.service.CategoryNoSqlQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CategoryController.class)
class CategoryControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private CategoryQueryHandler categoryQueryHandler;
    @MockitoBean
    private CategoryRequestMapper categoryRequestMapper;
    @MockitoBean
    private CategoryNoSqlQueryService categoryNoSqlQueryService;

    @Test
    @DisplayName("카테고리 상품 API가 perPage와 하위 카테고리 포함 여부를 MongoDB 조회에 전달한다")
    void getProductsByCategoryId_bindsDocumentedParameters() throws Exception {
        when(categoryRequestMapper.toCategoryProducts(eq(3L), eq(false), any()))
                .thenAnswer(invocation -> CategoryQuery.CategoryProducts.builder()
                        .categoryId(3L)
                        .includeSubCategories(false)
                        .request(invocation.getArgument(2))
                        .build());
        when(categoryNoSqlQueryService.getCategoryProducts(any()))
                .thenReturn(ProductResponse.CategoryProducts.builder().build());

        mockMvc.perform(get("/api/v1/categories/3/products")
                        .queryParam("includeSubcategories", "false")
                        .queryParam("page", "2")
                        .queryParam("perPage", "4")
                        .queryParam("sort", "created_at:asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<PaginationDto.PaginationRequest> requestCaptor =
                ArgumentCaptor.forClass(PaginationDto.PaginationRequest.class);
        verify(categoryRequestMapper).toCategoryProducts(eq(3L), eq(false), requestCaptor.capture());
        assertThat(requestCaptor.getValue().getPage()).isEqualTo(2);
        assertThat(requestCaptor.getValue().getSize()).isEqualTo(4);
        assertThat(requestCaptor.getValue().getSort()).isEqualTo("created_at:asc");
    }

    @Test
    @DisplayName("카테고리 상품 API는 허용 범위를 벗어난 perPage를 거부한다")
    void getProductsByCategoryId_rejectsOversizedPage() throws Exception {
        mockMvc.perform(get("/api/v1/categories/3/products")
                        .queryParam("perPage", "101"))
                .andExpect(status().isBadRequest());

        verify(categoryNoSqlQueryService, never()).getCategoryProducts(any());
    }
}
