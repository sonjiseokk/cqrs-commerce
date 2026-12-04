package com.example.ecommerce.controller;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.ProductRequestMapper;
import com.example.ecommerce.service.command.ProductCommandHandler;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProductControllerTest {

    @Mock private ProductQueryHandler queryHandler;
    @Mock private ProductCommandHandler commandHandler;
    @Mock private ProductRequestMapper productRequestMapper;
    @Mock private ProductNoSqlQueryService productNoSqlQueryService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ProductController controller = new ProductController(
                queryHandler,
                commandHandler,
                productRequestMapper,
                productNoSqlQueryService
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void latestEndpointUsesNoSqlServiceWithRequestedPagination() throws Exception {
        when(productNoSqlQueryService.getLatestProducts(any())).thenReturn(emptyResponse());

        mockMvc.perform(get("/api/v1/products/latest").param("page", "2").param("perPage", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("최신 상품 목록을 성공적으로 조회했습니다."));

        ArgumentCaptor<PaginationDto.PaginationRequest> captor = ArgumentCaptor.forClass(PaginationDto.PaginationRequest.class);
        verify(productNoSqlQueryService).getLatestProducts(captor.capture());
        assertThat(captor.getValue().getPage()).isEqualTo(2);
        assertThat(captor.getValue().getSize()).isEqualTo(25);
    }

    @Test
    void popularEndpointUsesNoSqlService() throws Exception {
        when(productNoSqlQueryService.getPopularProducts(any())).thenReturn(emptyResponse());

        mockMvc.perform(get("/api/v1/products/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isArray());

        verify(productNoSqlQueryService).getPopularProducts(any());
    }

    private ProductResponse.GetProductList emptyResponse() {
        return ProductResponse.GetProductList.builder()
                .items(List.of())
                .pagination(PaginationDto.PaginationInfo.builder()
                        .totalItems(0)
                        .totalPages(0)
                        .currentPage(1)
                        .perPage(10)
                        .build())
                .build();
    }
}
