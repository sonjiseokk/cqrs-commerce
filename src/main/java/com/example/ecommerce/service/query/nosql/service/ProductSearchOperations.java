package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 인기 상품 조회 (리뷰 수 + 평점 기준).
     * 정렬: rating.count DESC, rating.average DESC tie-break
     * ACTIVE 상품만 대상.
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 최신 상품 조회 (생성일 역순).
     * 정렬: createdAt DESC, _id DESC tie-break
     * ACTIVE 상품만 대상.
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 카테고리별 상품 조회 (페이징).
     * 매칭: categories.id IN (categoryIds)
     * ACTIVE 상품만 대상.
     */
    Page<ProductDocument> findProductsByCategory(List<Long> categoryIds, Pageable pageable);
}
