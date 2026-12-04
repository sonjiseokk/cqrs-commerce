package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.controller.mapper.CategoryRequestMapper;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.query.CategoryNoSqlQueryHandler;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/categories")
public class CategoryController {
    private final CategoryQueryHandler categoryQueryHandler;
    private final CategoryNoSqlQueryHandler categoryNoSqlQueryHandler;
    private final CategoryRequestMapper categoryRequestMapper;

    @GetMapping()
    public ResponseEntity<ApiResponse<?>> getAllCategories(@RequestParam(required = false) Integer level) {
        CategoryQuery.ListCategory query = categoryRequestMapper.toListCategory(level);
        List<CategoryDto.Category> response = categoryQueryHandler.getAllCategories(query);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * 특정 카테고리의 상품 목록 조회 (NoSQL)
     * GET /api/v1/categories/{categoryId}/products
     * <p>
     * MongoDB에서 카테고리(하위 카테고리 포함 여부 지정 가능) 상품 목록을 조회합니다.
     * 정렬 허용 필드: created_at, price, name (그 외 400)
     */
    @GetMapping("/{categoryId}/products")
    public ResponseEntity<ApiResponse<?>> getProductsByCategoryId(@PathVariable Long categoryId,
                                                                  @RequestParam(required = false, defaultValue = "true") Boolean includeSubcategories,
                                                                  @RequestParam(required = false, defaultValue = "1") Integer page,
                                                                  @RequestParam(required = false, defaultValue = "10") Integer perPage,
                                                                  @RequestParam(required = false, defaultValue = "created_at:desc") String sort) {
        PaginationDto.PaginationRequest request = PaginationDto.PaginationRequest.builder()
                .page(page)
                .size(perPage)
                .sort(sort)
                .build();

        CategoryQuery.CategoryProducts query = categoryRequestMapper.toCategoryProducts(categoryId, includeSubcategories, request);

        ProductResponse.CategoryProducts response = categoryNoSqlQueryHandler.getCategoryProducts(query);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "카테고리 상품 목록을 성공적으로 조회했습니다."
        ));
    }
}
