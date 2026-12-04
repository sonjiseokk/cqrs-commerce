package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    /**
     * 최신 상품 Top-N 조회 (createdAt desc, id desc)
     * DELETED 상태 제외
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 상품 Top-N 조회 (rating.count desc, rating.average desc)
     * DELETED 상태 제외
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리 상품 페이징 조회
     * DELETED 상태 제외
     */
    Page<ProductDocument> findCategoryProducts(List<Long> categoryIds, Pageable pageable);

}
