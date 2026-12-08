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
     * 최신 상품 조회 (삭제 제외, createdAt 내림차순)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 상품 조회 (삭제 제외, 리뷰 수 내림차순)
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리 ID 목록에 속하는 상품 페이지 조회 (삭제 제외)
     */
    Page<ProductDocument> searchProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);
}
