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
     * 인기 상품 조회 Query
     * - rating.average DESC, rating.count DESC 정렬
     */
    @Data
    @Builder
    public static class PopularProducts {
        private PaginationDto.PaginationRequest pagination;
    }

    /**
     * 최신 상품 조회 Query
     * - createdAt DESC 정렬
     */
    @Data
    @Builder
    public static class RecentProducts {
        private PaginationDto.PaginationRequest pagination;
    }

    /**
     * 카테고리별 상품 조회 Query
     * - categories._id 필터
     * - sort: recent(기본) | popular
     */
    @Data
    @Builder
    public static class CategoryProducts {
        private Long categoryId;
        private String sort; // "recent" | "popular"
        private PaginationDto.PaginationRequest pagination;
    }
}
