package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.CategoryRequestMapper;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * NoSQL(MongoDB) 조회 전용 컨트롤러
 * <p>
 * RDB 기반 기존 API(/api/v1/products, /api/v1/categories)와 무영향인
 * NoSQL 전용 조회 엔드포인트를 제공합니다.
 * <p>
 * rdb/ProductQueryService에 @Primary가 적용되어 있으므로
 * ProductQueryHandler 인터페이스 주입 시 충돌이 발생합니다.
 * 따라서 구체 클래스(ProductNoSqlQueryService)를 직접 주입합니다.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/nosql")
public class ProductNoSqlController {
    private final ProductNoSqlQueryService productNoSqlQueryService;
    private final CategoryRequestMapper categoryRequestMapper;

    /**
     * 최신 상품 목록을 조회합니다. (MongoDB 기반, 5개 고정)
     */
    @GetMapping("/products/new")
    public ResponseEntity<ApiResponse<?>> getNewProducts() {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getNewProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "최신 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 인기 상품 목록을 조회합니다. (MongoDB 기반, 5개 고정)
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
     * 특정 카테고리에 속한 상품 목록을 조회합니다. (MongoDB 기반)
     * <p>
     * includeSubCategories=true이면 하위 카테고리의 상품까지 포함합니다.
     */
    @GetMapping("/categories/{categoryId}/products")
    public ResponseEntity<ApiResponse<?>> getCategoryProducts(@PathVariable Long categoryId,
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
