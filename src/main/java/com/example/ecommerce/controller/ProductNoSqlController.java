package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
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
@RequestMapping("/api/v1/nosql/products")
@RequiredArgsConstructor
@Slf4j
public class ProductNoSqlController {
    private final ProductNoSqlQueryService productNoSqlQueryService;

    @GetMapping("/new")
    public ResponseEntity<ApiResponse<?>> getNewProducts() {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getNewProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "신규 상품 조회에 성공했습니다"
        ));
    }

    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<?>> getPopularProducts() {
        List<ProductDto.ProductSummary> response = productNoSqlQueryService.getPopularProducts();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "인기 상품 조회에 성공했습니다"
        ));
    }

    @GetMapping("/category/{categoryId}")
    public ResponseEntity<ApiResponse<?>> getCategoryProducts(@PathVariable Long categoryId,
                                                              @RequestParam(required = false, defaultValue = "true") Boolean includeSubcategories,
                                                              @RequestParam(required = false, defaultValue = "1") Integer page,
                                                              @RequestParam(required = false, defaultValue = "10") Integer size,
                                                              @RequestParam(required = false, defaultValue = "created_at:desc") String sort) {
        PaginationDto.PaginationRequest request = PaginationDto.PaginationRequest.builder()
                .page(page)
                .size(size)
                .sort(sort)
                .build();

        ProductResponse.CategoryProducts response = productNoSqlQueryService.getCategoryProducts(categoryId, includeSubcategories, request);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리별 상품 조회에 성공했습니다"
        ));
    }
}