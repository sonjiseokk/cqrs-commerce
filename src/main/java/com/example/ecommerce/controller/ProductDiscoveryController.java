package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.common.ErrorResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.discovery.ProductDiscoveryQuery;
import com.example.ecommerce.service.query.discovery.ProductDiscoveryQueryHandler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * NoSQL(discovery) 전용 상품 조회 컨트롤러.
 * <p>
 * 인기 상품 / 최신 상품 / 카테고리별 상품 조회를 MongoDB 경로로 제공한다.
 * 페이지네이션 입력(page)은 1-based이며, 서비스 호출 시 0-based로 변환한다.
 * 응답의 currentPage는 0-based(Page.getNumber()) 그대로 반환한다.
 */
@RestController
@RequestMapping("/api/v1/discovery")
@RequiredArgsConstructor
public class ProductDiscoveryController {

    private final ProductDiscoveryQueryHandler queryHandler;

    /**
     * 인기 상품 조회
     * GET /api/v1/discovery/products/popular
     * <p>
     * 리뷰가 있는 상품을 rating.count 내림차순으로 조회한다. (limit 5 고정)
     */
    @GetMapping("/products/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts() {
        List<ProductDto.ProductSummary> products =
                queryHandler.getPopularProducts(new ProductDiscoveryQuery.GetPopularProducts());

        return ResponseEntity.ok(ApiResponse.success(
                products,
                "인기 상품 조회에 성공했습니다."));
    }

    /**
     * 최신 상품 조회
     * GET /api/v1/discovery/products/new
     * <p>
     * createdAt 내림차순으로 최신 상품을 조회한다. (limit 5 고정)
     */
    @GetMapping("/products/new")
    public ResponseEntity<ApiResponse<?>> getNewProducts() {
        List<ProductDto.ProductSummary> products =
                queryHandler.getNewProducts(new ProductDiscoveryQuery.GetNewProducts());

        return ResponseEntity.ok(ApiResponse.success(
                products,
                "신상품 조회에 성공했습니다."));
    }

    /**
     * 카테고리별 상품 조회
     * GET /api/v1/discovery/categories/{categoryId}/products
     * <p>
     * 해당 카테고리(옵션에 따라 직접 하위 카테고리 포함)의 상품을 페이징하여 조회한다.
     * page는 1-based 입력이며 서비스에는 0-based로 전달한다.
     * sort는 화이트리스트(createdAt, price, name)만 허용하며, 위반 시 400을 반환한다.
     */
    @GetMapping("/categories/{categoryId}/products")
    public ResponseEntity<ApiResponse<?>> getCategoryProducts(
            @PathVariable Long categoryId,
            @RequestParam(defaultValue = "true") boolean includeSubcategories,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sort) {

        Page<ProductDto.ProductSummary> result = queryHandler.getCategoryProducts(
                new ProductDiscoveryQuery.GetCategoryProducts(
                        categoryId, includeSubcategories, page - 1, size, sort));

        PaginationDto.PaginationInfo pagination = PaginationDto.PaginationInfo.builder()
                .totalItems((int) result.getTotalElements())
                .totalPages((int) result.getTotalPages())
                .currentPage(result.getNumber())
                .perPage(result.getSize())
                .build();

        CategoryProductsResponse response = CategoryProductsResponse.builder()
                .items(result.getContent())
                .pagination(pagination)
                .build();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리별 상품 조회에 성공했습니다."));
    }

    /**
     * 정렬 화이트리스트 위반 등 잘못된 파라미터 입력을 400으로 변환한다.
     * (GetCategoryProducts 컴팩트 생성자의 SortField.resolveOrDefault → fromKey에서 발생)
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        // Map.of는 null 값을 허용하지 않으므로 메시지가 없는 예외에 대비한 폴백
        String detail = ex.getMessage() != null ? ex.getMessage() : "잘못된 파라미터 입력입니다.";

        ErrorResponse errorResponse = ErrorResponse.builder()
                .success(false)
                .error(ErrorResponse.Error.builder()
                        .code(String.valueOf(HttpStatus.BAD_REQUEST))
                        .message("잘못된 파라미터 입력입니다.")
                        .details(Map.of("input", detail))
                        .build())
                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    /**
     * 카테고리별 상품 조회 응답 — items + pagination 구조.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CategoryProductsResponse {
        private List<ProductDto.ProductSummary> items;
        private PaginationDto.PaginationInfo pagination;
    }
}