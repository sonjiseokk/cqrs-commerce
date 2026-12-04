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
 * 최신 Product 조회를 위한 NoSQL Document
 * - 등록일/수정일 기준 최신순 정렬
 */
@Document(collection = "product_latest")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductLatestDocument {

    @Id
    private Long id;

    @Indexed
    private String name;

    @Indexed
    private String slug;

    @Indexed
    private LocalDateTime createdAt;

    @Indexed
    private LocalDateTime updatedAt;

    private String status;

    private Long sellerId;

    private Long brandId;

    private Double averageRating;

    private Integer reviewCount;

    private LocalDateTime createdAtIndex;

    private LocalDateTime updatedAtIndex;

    public void setIndexDates(LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.createdAtIndex = createdAt;
        this.updatedAtIndex = updatedAt;
    }
}
