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
     * 인기 Product 조회용 Query
     * - 정렬 기준: rating.average desc, rating.count desc
     */
    @Data
    @Builder
    public static class GetPopularProducts {
        private PaginationDto.PaginationRequest pagination;
    }

    /**
     * 최신 Product 조회용 Query
     * - 정렬 기준: createdAt desc
     */
    @Data
    @Builder
    public static class GetRecentProducts {
        private PaginationDto.PaginationRequest pagination;
    }

    /**
     * 카테고리별 Product 조회용 Query
     * - 조건: categories.id 일치
     * - 정렬 기준: createdAt desc
     */
    @Data
    @Builder
    public static class GetProductsByCategory {
        private Long categoryId;
        private PaginationDto.PaginationRequest pagination;
    }
}
