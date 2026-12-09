package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    /**
     * 최신 상품 조회 (RDB getNewProducts parity: createdAt desc, id desc tie-break, limit 5).
     */
    List<ProductDocument> findNewProducts();

    /**
     * 인기 상품 조회 (RDB getPopularProducts parity: 리뷰 수 상위 5, 리뷰 없는 상품 제외).
     */
    List<ProductDocument> findPopularProducts();
}
