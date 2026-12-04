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
     * 인기 상품 목록 조회 (리뷰 수 기준, 리뷰 없는 상품 제외)
     * 정렬은 호출부(Pageable)에서 고정 구성한다.
     */
    Page<ProductDocument> findPopularProducts(Pageable pageable);

    /**
     * 최신 상품 목록 조회 (생성일 기준)
     * 정렬은 호출부(Pageable)에서 고정 구성한다.
     */
    Page<ProductDocument> findNewProducts(Pageable pageable);

    /**
     * 카테고리 ID 목록에 속한 상품 조회 (multikey: categories.id)
     */
    Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);
}
