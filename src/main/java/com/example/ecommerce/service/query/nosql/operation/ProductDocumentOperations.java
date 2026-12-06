package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    /**
     * 최신 상품 조회 (createdAt 기준 내림차순, 상위 5개)
     * RDB 구현과 동일하게 DELETED 상태는 제외
     */
    List<ProductDocument> findNewProducts();

    /**
     * 인기 상품 조회 (리뷰 수 기준 내림차순, 상위 5개)
     * RDB 구현과 동일하게 리뷰가 0개인 상품은 제외
     */
    List<ProductDocument> findPopularProducts();

    /**
     * 카테고리 ID 목록에 속한 상품 페이징 조회
     */
    Page<ProductDocument> findByCategoryIds(List<Long> categoryIds, Pageable pageable);
}
