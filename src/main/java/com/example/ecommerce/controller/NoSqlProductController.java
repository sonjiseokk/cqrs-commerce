package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.CategoryRequestMapper;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Slf4j
@RequestMapping("/api/v1/nosql")
@RequiredArgsConstructor
public class NoSqlProductController {
    private final ProductNoSqlQueryService productNoSqlQueryService;
    private final CategoryRequestMapper categoryRequestMapper;

    /**
     * 인기 상품 조회
     * GET /api/v1/nosql/products/popular
     * <p>
     * 인기 상품 목록을 조회합니다.
     *
     */
    @GetMapping("/products/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts() {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getPopularProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "인기 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 신상품 조회
     * GET /api/v1/nosql/products/new
     * <p>
     * 신상품 목록을 조회합니다.
     *
     */
    @GetMapping("/products/new")
    public ResponseEntity<ApiResponse<?>> getNewProducts() {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getNewProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "신상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 카테고리 상품 조회
     * GET /api/v1/nosql/categories/{categoryId}/products
     * <p>
     * 특정 카테고리의 상품 목록을 조회합니다.
     *
     */
    @GetMapping("/categories/{categoryId}/products")
    public ResponseEntity<ApiResponse<?>> getProductsByCategoryId(@PathVariable Long categoryId,
                                                                  @RequestParam(required = false, defaultValue = "true") Boolean includeSubcategories,
                                                                  @ModelAttribute PaginationDto.PaginationRequest request) {
        CategoryQuery.CategoryProducts query = categoryRequestMapper.toCategoryProducts(categoryId, includeSubcategories, request);

        ProductResponse.CategoryProducts response = productNoSqlQueryService.getCategoryProducts(query);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리 상품 목록을 성공적으로 조회했습니다."
        ));
    }
}
