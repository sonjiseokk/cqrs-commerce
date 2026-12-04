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
     * 최신 상품 조회 (생성일 기준, DELETED 제외)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 상품 조회 (리뷰 수 기준 상위 N개, 리뷰 없는 상품과 DELETED 제외)
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리 ID 목록에 속한 상품 조회 (DELETED 제외, 페이징 지원)
     */
    Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);
}
