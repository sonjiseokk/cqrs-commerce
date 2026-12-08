package com.example.ecommerce.controller;

import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.discovery.ProductDiscoveryQuery;
import com.example.ecommerce.service.query.discovery.ProductDiscoveryQueryHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc standalone tests for {@link ProductDiscoveryController}.
 *
 * <p>No Spring context / no embedded Mongo: the controller is wired with a
 * mocked {@link ProductDiscoveryQueryHandler} via standaloneSetup, so the
 * controller's own @ExceptionHandler(IllegalArgumentException) is exercised.
 *
 * <p>JSON key naming follows the actual production serialization (camelCase):
 * ApiResponse -> success/data/message, PaginationInfo -> totalItems/totalPages/
 * currentPage/perPage. (API_SPEC.md mentions snake_case keys such as
 * total_items/current_page/per_page, which do NOT match the code; assertions
 * below follow the code.)
 */
@ExtendWith(MockitoExtension.class)
class ProductDiscoveryControllerTest {

    @Mock
    private ProductDiscoveryQueryHandler queryHandler;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ProductDiscoveryController(queryHandler))
                .build();
    }

    // ------------------------------------------------------------------
    // Happy path: popular products
    // ------------------------------------------------------------------

    @Test
    void getPopularProducts_returns200_withSuccessTrueAndDataArray() throws Exception {
        when(queryHandler.getPopularProducts(any(ProductDiscoveryQuery.GetPopularProducts.class)))
                .thenReturn(List.of(sampleSummary(1L, "Product A")));

        mockMvc.perform(get("/api/v1/discovery/products/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Product A"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    // ------------------------------------------------------------------
    // Happy path: new products
    // ------------------------------------------------------------------

    @Test
    void getNewProducts_returns200_withSuccessTrueAndDataArray() throws Exception {
        when(queryHandler.getNewProducts(any(ProductDiscoveryQuery.GetNewProducts.class)))
                .thenReturn(List.of(sampleSummary(2L, "Product B"), sampleSummary(3L, "Product C")));

        mockMvc.perform(get("/api/v1/discovery/products/new"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[1].id").value(3))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    // ------------------------------------------------------------------
    // Happy path: category products with default parameters
    // page=1 (1-based input) must reach the handler as page()=0 (0-based)
    // ------------------------------------------------------------------

    @Test
    void getCategoryProducts_defaults_returns200_withItemsAndPagination_andConvertsPageToZeroBased()
            throws Exception {
        ArgumentCaptor<ProductDiscoveryQuery.GetCategoryProducts> captor =
                ArgumentCaptor.forClass(ProductDiscoveryQuery.GetCategoryProducts.class);
        when(queryHandler.getCategoryProducts(captor.capture()))
                .thenReturn(new PageImpl<>(
                        List.of(sampleSummary(100L, "Category Product")),
                        PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/discovery/categories/5/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(100))
                .andExpect(jsonPath("$.data.pagination").exists())
                .andExpect(jsonPath("$.data.pagination.totalItems").value(1))
                .andExpect(jsonPath("$.data.pagination.totalPages").value(1))
                .andExpect(jsonPath("$.data.pagination.currentPage").value(0))
                .andExpect(jsonPath("$.data.pagination.perPage").value(10))
                .andExpect(jsonPath("$.message").isNotEmpty());

        ProductDiscoveryQuery.GetCategoryProducts captured = captor.getValue();
        assertThat(captured.categoryId()).isEqualTo(5L);
        assertThat(captured.includeSubcategories()).isTrue();   // default true
        assertThat(captured.page()).isZero();                   // 1-based input -> 0-based
        assertThat(captured.size()).isEqualTo(10);              // default size
        assertThat(captured.sort()).isEqualTo("createdAt");     // default sort
    }

    // ------------------------------------------------------------------
    // Happy path variant: explicit non-default parameters
    // ------------------------------------------------------------------

    @Test
    void getCategoryProducts_explicitParams_passesThroughConvertedValues() throws Exception {
        ArgumentCaptor<ProductDiscoveryQuery.GetCategoryProducts> captor =
                ArgumentCaptor.forClass(ProductDiscoveryQuery.GetCategoryProducts.class);
        when(queryHandler.getCategoryProducts(captor.capture()))
                .thenReturn(new PageImpl<>(
                        List.of(sampleSummary(7L, "P7"), sampleSummary(8L, "P8")),
                        PageRequest.of(2, 5), 7));

        mockMvc.perform(get("/api/v1/discovery/categories/9/products")
                        .param("includeSubcategories", "false")
                        .param("page", "3")
                        .param("size", "5")
                        .param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.pagination.totalItems").value(7))
                .andExpect(jsonPath("$.data.pagination.totalPages").value(2))
                .andExpect(jsonPath("$.data.pagination.currentPage").value(2))
                .andExpect(jsonPath("$.data.pagination.perPage").value(5));

        ProductDiscoveryQuery.GetCategoryProducts captured = captor.getValue();
        assertThat(captured.categoryId()).isEqualTo(9L);
        assertThat(captured.includeSubcategories()).isFalse();
        assertThat(captured.page()).isEqualTo(2);   // page=3 input -> 0-based 2
        assertThat(captured.size()).isEqualTo(5);
        assertThat(captured.sort()).isEqualTo("name");
    }

    // ------------------------------------------------------------------
    // Boundary: invalid sort key -> 400 via controller @ExceptionHandler
    // The IllegalArgumentException is thrown while constructing the
    // GetCategoryProducts record inside the controller method, BEFORE the
    // handler is invoked, so the mock handler is never touched.
    // ------------------------------------------------------------------

    @Test
    void getCategoryProducts_invalidSortKey_returns400_withErrorResponseShape() throws Exception {
        mockMvc.perform(get("/api/v1/discovery/categories/1/products")
                        .param("sort", "invalidKey"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").exists())
                .andExpect(jsonPath("$.error.code").value("400 BAD_REQUEST"))
                .andExpect(jsonPath("$.error.message").isNotEmpty())
                .andExpect(jsonPath("$.error.details").exists())
                .andExpect(jsonPath("$.error.details.input").isNotEmpty());

        verifyNoInteractions(queryHandler);
    }

    // ------------------------------------------------------------------
    // Fixture helper
    // ------------------------------------------------------------------

    private ProductDto.ProductSummary sampleSummary(long id, String name) {
        return ProductDto.ProductSummary.builder()
                .id(id)
                .name(name)
                .status("ACTIVE")
                .inStock(true)
                .build();
    }
}