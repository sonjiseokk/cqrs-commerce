package com.example.ecommerce.service.query;

import com.example.ecommerce.service.dto.PaginationDto;
import lombok.Builder;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class ProductQuery {
    @Data
    @Builder
    public static class ListProducts {
        private String status;
        private BigDecimal minPrice;
        private BigDecimal maxPrice;
        private List<Long> category;
        private Long seller;
        private Long brand;
        private Boolean inStock;
        private String search;

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate createdFrom;

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate createdTo;

        private PaginationDto.PaginationRequest pagination;
    }

    @Data
    @Builder
    public static class GetProduct {
        private Long productId;
    }

    /**
     * 인기 상품 조회 (MongoDB)
     * - rating.average DESC, rating.count DESC 고정 정렬
     */
    @Data
    @Builder
    public static class PopularProducts {
        @Builder.Default
        private int page = 1;
        @Builder.Default
        private int size = 10;
    }

    /**
     * 최신 상품 조회 (MongoDB)
     * - createdAt DESC 고정 정렬
     */
    @Data
    @Builder
    public static class LatestProducts {
        @Builder.Default
        private int page = 1;
        @Builder.Default
        private int size = 10;
    }

    /**
     * 카테고리별 상품 조회 (MongoDB)
     * - categories.id IN [categoryIds] 필터
     */
    @Data
    @Builder
    public static class CategoryProducts {
        private Long categoryId;
        @Builder.Default
        private boolean includeSubCategories = true;
        private PaginationDto.PaginationRequest pagination;
    }
}
