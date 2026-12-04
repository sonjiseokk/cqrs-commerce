package com.example.ecommerce.controller;

import com.example.ecommerce.common.ApiResponse;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/main")
@RequiredArgsConstructor
public class MainController {
    private final ProductNoSqlQueryService productNoSqlQueryService;
    private final CategoryDocumentRepository categoryDocumentRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<?>> main() {
        List<ProductDto.ProductSummary> newProducts = productNoSqlQueryService.getNewProducts();
        List<ProductDto.ProductSummary> popularProducts = productNoSqlQueryService.getPopularProducts();
        List<CategoryDto.FeaturedCategory> featuredCategories = getFeaturedCategories();

        ProductResponse.MainPage response = ProductResponse.MainPage.builder()
                .newProducts(newProducts)
                .popularProducts(popularProducts)
                .featuredCategories(featuredCategories)
                .build();

        return ResponseEntity.ok(ApiResponse.success(
                response,
                "메인 페이지 상품 목록을 성공적으로 조회했습니다."
        ));
    }

    /**
     * MongoDB에서 상위 카테고리 조회 (featuredCategories용)
     */
    private List<CategoryDto.FeaturedCategory> getFeaturedCategories() {
        List<CategoryDocument> categories = categoryDocumentRepository.findByLevel(1);

        return categories.stream()
                .map(cat -> CategoryDto.FeaturedCategory.builder()
                        .id(cat.getId())
                        .name(cat.getName())
                        .slug(cat.getSlug())
                        .imageUrl(cat.getImageUrl())
                        .productCount(0L)
                        .build())
                .toList();
    }
}
