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

    @Data
    @Builder
    public static class GetPopularProducts {
        @Builder.Default
        private int limit = 5;
    }

    @Data
    @Builder
    public static class GetLatestProducts {
        @Builder.Default
        private int limit = 5;
    }

    @Data
    @Builder
    public static class GetCategoryProducts {
        private Long categoryId;
        @Builder.Default
        private boolean includeSubCategories = true;
        private PaginationDto.PaginationRequest pagination;
    }
}
