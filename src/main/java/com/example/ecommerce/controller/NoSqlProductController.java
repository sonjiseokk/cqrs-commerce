package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/nosql/products")
public class NoSqlProductController {
    private final ProductNoSqlQueryService productNoSqlQueryService;

    /**
     * 최신 상품 조회
     * GET /api/v1/nosql/products/new
     */
    @GetMapping("/new")
    public ResponseEntity<ApiResponse<?>> getNewProducts() {
        var response = productNoSqlQueryService.getNewProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "최신 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 인기 상품 조회
     * GET /api/v1/nosql/products/popular
     */
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts() {
        var response = productNoSqlQueryService.getPopularProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "인기 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 카테고리별 상품 조회
     * GET /api/v1/nosql/products/category/{categoryId}
     */
    @GetMapping("/category/{categoryId}")
    public ResponseEntity<ApiResponse<?>> getCategoryProducts(@PathVariable Long categoryId,
                                                              @RequestParam(defaultValue = "1") int page,
                                                              @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        ProductResponse.GetProductList response = productNoSqlQueryService.getCategoryProducts(categoryId, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리 상품 목록을 성공적으로 조회했습니다."
        ));
    }
}