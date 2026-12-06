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
     * 인기 상품을 조회한다. rating.count > 0 조건, rating.count DESC + id DESC 고정 정렬.
     */
    Page<ProductDocument> findPopularProducts(Pageable pageable);

    /**
     * 최신 상품을 조회한다. createdAt DESC + id DESC 고정 정렬.
     */
    Page<ProductDocument> findLatestProducts(Pageable pageable);

    /**
     * 카테고리별 상품을 조회한다. categories.id == categoryId 직속 매칭, createdAt DESC + id DESC 고정 정렬.
     */
    Page<ProductDocument> findProductsByCategory(Long categoryId, Pageable pageable);
}
