package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    /**
     * 최신 상품 조회 (createdAt 내림차순, 동일 시 id 내림차순)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 상품 조회 (리뷰 수 내림차순, 리뷰가 있는 상품만)
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리 ID 목록에 속한 상품 페이징 조회
     */
    Page<ProductDocument> findByCategoryIds(List<Long> categoryIds, Pageable pageable);
}
