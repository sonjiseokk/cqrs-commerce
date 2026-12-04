package com.example.ecommerce.service.query.nosql.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * 인기 Product 조회를 위한 NoSQL Document
 * - 조회수, 판매량, 평점 등을 기반으로 인기순 정렬
 */
@Document(collection = "product_popularity")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductPopularityDocument {

    @Id
    private Long id;

    @Indexed
    private String name;

    @Indexed
    private String slug;

    private Integer viewCount;

    private Integer saleCount;

    private Double averageRating;

    private Integer reviewCount;

    private LocalDateTime lastViewedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public void incrementViewCount() {
        this.viewCount++;
        this.lastViewedAt = LocalDateTime.now();
    }

    public void incrementSaleCount() {
        this.saleCount++;
    }

    public double calculatePopularityScore() {
        // 가중치 기반 인기 점수 계산
        // 조회수: 1 점, 판매량: 10 점, 평점: 50 점
        return (viewCount * 1.0) + (saleCount * 10.0) + (averageRating * 50.0);
    }

    public void setStatus(String status) {
        // Status 필드가 필요할 경우 추가
        // 현재는 기본 필드가 없으므로 필요시 추가
    }
}
