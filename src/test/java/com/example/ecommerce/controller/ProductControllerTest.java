package com.example.ecommerce.controller;

import com.example.ecommerce.controller.mapper.ProductRequestMapper;
import com.example.ecommerce.service.command.ProductCommandHandler;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
class ProductControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @MockitoBean(name = "queryHandler")
    private ProductQueryHandler queryHandler;
    @MockitoBean
    private ProductCommandHandler commandHandler;
    @MockitoBean
    private ProductRequestMapper productRequestMapper;
    @MockitoBean(name = "productNoSqlQueryService")
    private ProductNoSqlQueryService productNoSqlQueryService;

    @Test
    @DisplayName("최신 상품 API가 MongoDB 조회 결과를 반환한다")
    void getLatestProducts_returnsOk() throws Exception {
        when(productNoSqlQueryService.getNewProducts())
                .thenReturn(List.of(ProductDto.ProductSummary.builder().id(1L).name("latest").build()));

        mockMvc.perform(get("/api/v1/products/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1L))
                .andExpect(jsonPath("$.data[0].name").value("latest"));
    }

    @Test
    @DisplayName("인기 상품 API가 빈 목록도 정상 반환한다")
    void getPopularProducts_returnsEmptyList() throws Exception {
        when(productNoSqlQueryService.getPopularProducts()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/products/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data").isEmpty());
    }
}
