package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    /**
     * 최신 상품 조회 (createdAt 내림차순, tie-break id 내림차순)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 상품 조회 (리뷰 수 rating.count 내림차순, 리뷰가 있는 상품만)
     */
    List<ProductDocument> findPopularProducts(int limit);

}
