package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/products")
public class ProductNoSqlController {
    private final ProductNoSqlQueryService productNoSqlQueryService;

    /**
     * 인기 상품 목록 조회 (NoSQL)
     * GET /api/v1/products/popular
     * 정렬: rating.count desc, rating.average desc, createdAt desc (고정)
     */
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts(@ModelAttribute PaginationDto.PaginationRequest pagination) {
        ProductResponse.GetProductList response = productNoSqlQueryService.getPopularProducts(pagination);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "인기 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 최신 상품 목록 조회 (NoSQL)
     * GET /api/v1/products/latest
     * 정렬: createdAt desc, id desc (고정)
     */
    @GetMapping("/latest")
    public ResponseEntity<ApiResponse<?>> getLatestProducts(@ModelAttribute PaginationDto.PaginationRequest pagination) {
        ProductResponse.GetProductList response = productNoSqlQueryService.getLatestProducts(pagination);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "최신 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 카테고리별 상품 목록 조회 (NoSQL)
     * GET /api/v1/products/categories/{categoryId}
     * includeSubcategories=true 면 하위 카테고리 전체 포함
     */
    @GetMapping("/categories/{categoryId}")
    public ResponseEntity<ApiResponse<?>> getProductsByCategory(@PathVariable Long categoryId,
                                                                @RequestParam(required = false, defaultValue = "true") Boolean includeSubcategories,
                                                                @ModelAttribute PaginationDto.PaginationRequest pagination) {
        ProductResponse.CategoryProducts response = productNoSqlQueryService.getCategoryProducts(categoryId, includeSubcategories, pagination);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리별 상품 목록을 성공적으로 조회했습니다."
        ));
    }
}