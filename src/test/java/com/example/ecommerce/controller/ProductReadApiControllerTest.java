package com.example.ecommerce.controller;

import com.example.ecommerce.config.JacksonConfig;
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
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductReadApiControllerTest {

    private ProductNoSqlQueryService productNoSqlQueryService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        productNoSqlQueryService = mock(ProductNoSqlQueryService.class);
        ProductController controller = new ProductController(
                mock(ProductQueryHandler.class),
                mock(ProductCommandHandler.class),
                mock(ProductRequestMapper.class),
                productNoSqlQueryService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(
                        new JacksonConfig().objectMapper()))
                .build();
    }

    @Test
    @DisplayName("최신 상품 API는 limit만큼 NoSQL 상품을 조회한다")
    void shouldReturnLatestProducts() throws Exception {
        ProductDto.ProductSummary product = ProductDto.ProductSummary.builder().id(1L).build();
        when(productNoSqlQueryService.getLatestProducts(3)).thenReturn(List.of(product));

        mockMvc.perform(get("/api/v1/products/latest").param("limit", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1L));

        verify(productNoSqlQueryService).getLatestProducts(3);
    }

    @Test
    @DisplayName("인기 상품 API는 limit만큼 NoSQL 상품을 조회한다")
    void shouldReturnPopularProducts() throws Exception {
        ProductDto.ProductSummary product = ProductDto.ProductSummary.builder().id(2L).build();
        when(productNoSqlQueryService.getPopularProducts(5)).thenReturn(List.of(product));

        mockMvc.perform(get("/api/v1/products/popular").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(2L));

        verify(productNoSqlQueryService).getPopularProducts(5);
    }

    @Test
    @DisplayName("카테고리 상품 API는 perPage 요청값을 NoSQL 페이징 크기로 전달한다")
    void shouldReturnProductsByCategory() throws Exception {
        ProductResponse.GetProductList response = ProductResponse.GetProductList.builder()
                .items(List.of())
                .pagination(PaginationDto.PaginationInfo.builder()
                        .totalItems(0)
                        .totalPages(0)
                        .currentPage(2)
                        .perPage(3)
                        .build())
                .build();
        when(productNoSqlQueryService.getProductsByCategory(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.any(PaginationDto.PaginationRequest.class)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/products/categories/7")
                        .param("page", "2")
                        .param("perPage", "3")
                        .param("sort", "created_at:desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.pagination.current_page").value(2))
                .andExpect(jsonPath("$.data.pagination.per_page").value(3));

        ArgumentCaptor<PaginationDto.PaginationRequest> captor =
                ArgumentCaptor.forClass(PaginationDto.PaginationRequest.class);
        verify(productNoSqlQueryService).getProductsByCategory(
                org.mockito.ArgumentMatchers.eq(7L),
                captor.capture());
        assertThat(captor.getValue().getPage()).isEqualTo(2);
        assertThat(captor.getValue().getSize()).isEqualTo(3);
        assertThat(captor.getValue().getSort()).isEqualTo("created_at:desc");
    }

    @Test
    @DisplayName("카테고리 상품 API는 허용 범위를 넘는 perPage를 거부한다")
    void shouldRejectOversizedCategoryPage() throws Exception {
        mockMvc.perform(get("/api/v1/products/categories/7")
                        .param("perPage", "101"))
                .andExpect(status().isBadRequest());
    }
}
