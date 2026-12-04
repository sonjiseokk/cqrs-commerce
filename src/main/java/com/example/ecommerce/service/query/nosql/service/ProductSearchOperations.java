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
     * 인기 상품 조회 (rating.average desc, rating.count desc, createdAt desc)
     * ACTIVE 상품만 대상.
     */
    Page<ProductDocument> findPopularProducts(Pageable pageable);

    /**
     * 최신 상품 조회 (createdAt desc)
     * ACTIVE 상품만 대상.
     */
    Page<ProductDocument> findLatestProducts(Pageable pageable);

    /**
     * 카테고리별 상품 조회 (categories.id 일치, createdAt desc)
     * ACTIVE 상품만 대상.
     */
    Page<ProductDocument> findProductsByCategory(Long categoryId, Pageable pageable);
}
