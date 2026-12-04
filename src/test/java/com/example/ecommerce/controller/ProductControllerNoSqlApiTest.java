package com.example.ecommerce.controller;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.ProductRequestMapper;
import com.example.ecommerce.service.command.ProductCommandHandler;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProductControllerNoSqlApiTest {

    @Mock
    private ProductQueryHandler queryHandler;
    @Mock
    private ProductNoSqlQueryService productNoSqlQueryService;
    @Mock
    private ProductCommandHandler commandHandler;
    @Mock
    private ProductRequestMapper productRequestMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ProductController controller = new ProductController(
                queryHandler,
                productNoSqlQueryService,
                commandHandler,
                productRequestMapper
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("최신 상품 API는 NoSQL 조회 결과를 반환한다")
    void shouldReturnLatestProductsFromNoSql() throws Exception {
        ProductDto.ProductSummary product = ProductDto.ProductSummary.builder()
                .id(1L)
                .name("latest")
                .build();
        when(productNoSqlQueryService.getNewProducts()).thenReturn(List.of(product));

        mockMvc.perform(get("/api/v1/products/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1L))
                .andExpect(jsonPath("$.data[0].name").value("latest"));

        verify(productNoSqlQueryService).getNewProducts();
    }

    @Test
    @DisplayName("인기 상품 API는 NoSQL 조회 결과를 반환한다")
    void shouldReturnPopularProductsFromNoSql() throws Exception {
        ProductDto.ProductSummary product = ProductDto.ProductSummary.builder()
                .id(2L)
                .name("popular")
                .reviewCount(20)
                .build();
        when(productNoSqlQueryService.getPopularProducts()).thenReturn(List.of(product));

        mockMvc.perform(get("/api/v1/products/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(2L))
                .andExpect(jsonPath("$.data[0].reviewCount").value(20));

        verify(productNoSqlQueryService).getPopularProducts();
    }

    @Test
    @DisplayName("카테고리 상품 API는 페이지 조건과 카테고리 ID를 전달한다")
    void shouldPassCategoryAndPaginationToNoSql() throws Exception {
        ProductResponse.GetProductList response = ProductResponse.GetProductList.builder()
                .items(List.of())
                .pagination(PaginationDto.PaginationInfo.builder()
                        .totalItems(0)
                        .totalPages(0)
                        .currentPage(2)
                        .perPage(3)
                        .build())
                .build();
        when(productNoSqlQueryService.getProductsByCategory(eq(10L), any()))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/products/categories/10")
                        .param("page", "2")
                        .param("size", "3")
                        .param("sort", "created_at:asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.pagination.currentPage").value(2))
                .andExpect(jsonPath("$.data.pagination.perPage").value(3));

        ArgumentCaptor<PaginationDto.PaginationRequest> captor =
                ArgumentCaptor.forClass(PaginationDto.PaginationRequest.class);
        verify(productNoSqlQueryService).getProductsByCategory(eq(10L), captor.capture());
        assertThat(captor.getValue().getPage()).isEqualTo(2);
        assertThat(captor.getValue().getSize()).isEqualTo(3);
        assertThat(captor.getValue().getSort()).isEqualTo("created_at:asc");
    }

    @Test
    @DisplayName("카테고리 ID가 숫자가 아니면 400을 반환한다")
    void shouldReturnBadRequestWhenCategoryIdIsNotNumeric() throws Exception {
        mockMvc.perform(get("/api/v1/products/categories/not-a-number"))
                .andExpect(status().isBadRequest());

        verify(productNoSqlQueryService, never()).getProductsByCategory(any(), any());
    }
}
