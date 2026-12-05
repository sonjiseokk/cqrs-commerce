package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 최신 상품 조회 (createdAt desc, _id tie-break)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 상품 조회 (rating.count desc, 리뷰 없는 상품 제외)
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리 ID 목록에 속한 상품 조회 (페이징 + 정렬)
     */
    Page<ProductDocument> searchProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);
}
