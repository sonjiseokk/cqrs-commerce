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
     * 최신 Product 조회 (createdAt DESC, LIMIT 5)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 Product 조회 (rating.count DESC, LIMIT 5)
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리별 Product 조회 (categories.id IN 필터 + 페이징)
     */
    Page<ProductDocument> findByCategoryId(Long categoryId, Pageable pageable);
}
