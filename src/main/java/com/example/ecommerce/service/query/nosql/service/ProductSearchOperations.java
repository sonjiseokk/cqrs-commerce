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
     * 인기 상품 조회 (rating.average DESC, rating.count DESC, status=ACTIVE)
     *
     * @param limit 조회할 상품 수 (1 ~ 50)
     * @return 인기 상품 목록
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 최신 상품 조회 (createdAt DESC, status=ACTIVE)
     *
     * @param limit 조회할 상품 수 (1 ~ 50)
     * @return 최신 상품 목록
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 카테고리별 상품 조회 (categories.id 매칭, 페이징 지원)
     *
     * @param categoryId 카테고리 ID
     * @param pageable  페이징 정보
     * @return 카테고리에 속한 상품 페이지
     */
    Page<ProductDocument> findProductsByCategory(Long categoryId, Pageable pageable);
}
