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
     * 인기 상품 조회 쿼리.
     * 정렬 기준: rating.average desc (리뷰 평점 높은 순), status=ACTIVE 필터.
     */
    @Data
    @Builder
    public static class PopularProducts {
        private PaginationDto.PaginationRequest pagination;
    }

    /**
     * 최신 상품 조회 쿼리.
     * 정렬 기준: createdAt desc, status=ACTIVE 필터.
     */
    @Data
    @Builder
    public static class LatestProducts {
        private PaginationDto.PaginationRequest pagination;
    }

    /**
     * 카테고리별 상품 조회 쿼리.
     * 필터: categories.id = categoryId, status=ACTIVE 필터.
     * 정렬: pagination.sort (기본 createdAt desc).
     */
    @Data
    @Builder
    public static class CategoryProducts {
        private Long categoryId;
        private PaginationDto.PaginationRequest pagination;
    }
}
