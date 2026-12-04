package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.CategoryRequestMapper;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.ProductNoSqlQueryHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * NoSQL(MongoDB) 기반 Product 조회 전용 컨트롤러.
 * 기존 RDB 기반 ProductController(@Primary)와 분리하여 RDB/NoSQL API 공존.
 */
@RestController
@Slf4j
@RequestMapping("/api/v1/nosql/products")
@RequiredArgsConstructor
public class ProductNoSqlController {
    private final ProductNoSqlQueryHandler productNoSqlQueryHandler;
    private final CategoryRequestMapper categoryRequestMapper;

    /**
     * 인기 상품 조회 (NoSQL)
     * GET /api/v1/nosql/products/popular
     * <p>
     * 리뷰 수 + 평점 기준으로 정렬된 인기 상품을 조회합니다.
     * 정렬: rating.count DESC, rating.average DESC tie-break
     *
     * @param limit 조회할 상품 수 (기본값 5, 최대 50)
     */
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts(
            @RequestParam(defaultValue = "5") int limit) {
        List<ProductDto.ProductSummary> response = productNoSqlQueryHandler.getPopularProducts(limit);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "인기 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 최신 상품 조회 (NoSQL)
     * GET /api/v1/nosql/products/latest
     * <p>
     * 생성일 역순으로 정렬된 최신 상품을 조회합니다.
     * 정렬: createdAt DESC, _id DESC tie-break
     *
     * @param limit 조회할 상품 수 (기본값 5, 최대 50)
     */
    @GetMapping("/latest")
    public ResponseEntity<ApiResponse<?>> getNewProducts(
            @RequestParam(defaultValue = "5") int limit) {
        List<ProductDto.ProductSummary> response = productNoSqlQueryHandler.getNewProducts(limit);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "최신 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 카테고리별 상품 조회 (NoSQL)
     * GET /api/v1/nosql/products/category/{categoryId}
     * <p>
     * 특정 카테고리에 속한 상품 목록을 조회합니다.
     * includeSubcategories=true 시 하위 카테고리의 상품도 함께 조회합니다.
     *
     * @param categoryId          카테고리 ID
     * @param includeSubcategories 하위 카테고리 포함 여부 (기본값 true)
     * @param request             페이징/정렬 요청
     */
    @GetMapping("/category/{categoryId}")
    public ResponseEntity<ApiResponse<?>> getProductsByCategory(
            @PathVariable Long categoryId,
            @RequestParam(required = false, defaultValue = "true") Boolean includeSubcategories,
            @ModelAttribute PaginationDto.PaginationRequest request) {
        CategoryQuery.CategoryProducts query = categoryRequestMapper.toCategoryProducts(categoryId, includeSubcategories, request);

        ProductResponse.CategoryProducts response = productNoSqlQueryHandler.getCategoryProducts(query);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리 상품 목록을 성공적으로 조회했습니다."
        ));
    }
}
