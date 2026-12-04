package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * NoSQL(MongoDB) 기반 Product 조회 API 컨트롤러
 *
 * - 인기 Product 조회: GET /api/v1/products/popular
 * - 최신 Product 조회: GET /api/v1/products/new
 * - 카테고리별 Product 조회: GET /api/v1/products/category/{categoryId}
 *
 * 기존 ProductController(RDB @Primary 경로)와 분리된 NoSQL 읽기 전용 컨트롤러.
 * CDC를 통해 RDB에서 MongoDB로 동기화된 데이터를 기반으로 조회한다.
 */
@RestController
@Slf4j
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductNoSqlQueryController {
    private final ProductNoSqlQueryService productNoSqlQueryService;

    /**
     * 인기 Product 조회 (NoSQL)
     * GET /api/v1/products/popular
     *
     * 정렬 기준: rating.count(리뷰 수) desc, id desc tie-break
     * 조건: rating.count > 0 (리뷰가 존재하는 상품만)
     *
     * @param limit 조회할 상품 수 (기본값 5)
     */
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts(
            @RequestParam(defaultValue = "5") int limit) {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getPopularProducts(limit);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "인기 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 최신 Product 조회 (NoSQL)
     * GET /api/v1/products/new
     *
     * 정렬 기준: createdAt desc, id desc tie-break
     *
     * @param limit 조회할 상품 수 (기본값 5)
     */
    @GetMapping("/new")
    public ResponseEntity<ApiResponse<?>> getNewProducts(
            @RequestParam(defaultValue = "5") int limit) {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getNewProducts(limit);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "최신 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 카테고리별 Product 조회 (NoSQL)
     * GET /api/v1/products/category/{categoryId}
     *
     * 조건: categories.id == categoryId
     * 정렬 기준: createdAt desc (기본)
     * 페이징 지원
     *
     * @param categoryId 카테고리 ID
     * @param page 페이지 번호 (1부터 시작, 기본값 1)
     * @param size 페이지 당 상품 수 (기본값 10)
     */
    @GetMapping("/category/{categoryId}")
    public ResponseEntity<ApiResponse<?>> getProductsByCategory(
            @PathVariable Long categoryId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page - 1, size);

        ProductResponse.CategoryProducts response = productNoSqlQueryService.getProductsByCategory(categoryId, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리별 상품 목록을 성공적으로 조회했습니다."
        ));
    }
}