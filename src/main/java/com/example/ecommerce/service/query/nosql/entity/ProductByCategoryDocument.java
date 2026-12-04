package com.example.ecommerce.service.query.nosql.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

/**
 * 카테고리별 Product 조회를 위한 NoSQL Document
 * - 카테고리 ID → Product 목록 매핑
 */
@Document(collection = "product_by_category")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@CompoundIndexes({
        @CompoundIndex(name = "category_product_idx", def = "{'categoryId': 1, 'productId': 1}")
})
public class ProductByCategoryDocument {

    @Id
    private String id; // "categoryId_productId" 형식

    @Indexed
    private Long categoryId;

    @Indexed
    private Long productId;

    private String productName;

    private String productSlug;

    private String productStatus;

    private Double productRating;

    private Integer productReviewCount;

    private Long sellerId;

    private Long brandId;

    private String primaryImageUrl;

    private Double basePrice;

    private Double salePrice;

    private String currency;

    public static String generateId(Long categoryId, Long productId) {
        return categoryId + "_" + productId;
    }
}
