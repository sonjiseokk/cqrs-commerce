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
     * 최신 상품 조회 (createdAt 내림차순)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 상품 조회 (rating.count 내림차순, rating이 없으면 0 취급)
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리별 상품 조회 (categories.id 또는 categories.parent.id 매칭)
     */
    Page<ProductDocument> findByCategory(Long categoryId, boolean includeSubcategories, Pageable pageable);
}
