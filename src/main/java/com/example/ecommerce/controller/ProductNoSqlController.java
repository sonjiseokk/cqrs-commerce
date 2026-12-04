package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Slf4j
@RequestMapping("/api/v1/nosql/products")
@RequiredArgsConstructor
public class ProductNoSqlController {

    private final ProductNoSqlQueryService productNoSqlQueryService;

    /**
     * 인기 상품 목록 조회
     * GET /api/v1/nosql/products/popular
     */
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts() {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getPopularProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "인기 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 최신 상품 목록 조회
     * GET /api/v1/nosql/products/new
     */
    @GetMapping("/new")
    public ResponseEntity<ApiResponse<?>> getNewProducts() {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getNewProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "최신 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 카테고리별 상품 목록 조회
     * GET /api/v1/nosql/products/category/{categoryId}
     */
    @GetMapping("/category/{categoryId}")
    public ResponseEntity<ApiResponse<?>> getProductsByCategory(@PathVariable Long categoryId,
                                                                @RequestParam(defaultValue = "1") int page,
                                                                @RequestParam(defaultValue = "10") int perPage) {
        ProductResponse.GetProductList response =
                productNoSqlQueryService.getProductsByCategory(categoryId, page, perPage);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리별 상품 목록을 성공적으로 조회했습니다."
        ));
    }
}
