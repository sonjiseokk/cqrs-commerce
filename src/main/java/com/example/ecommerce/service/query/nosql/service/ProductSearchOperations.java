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
     * 최신 Product 조회 (createdAt desc, id desc tie-break)
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 Product 조회 (rating.count desc, id desc tie-break, rating.count > 0)
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리별 Product 조회 (categories.id == categoryId, 페이징)
     */
    Page<ProductDocument> findProductsByCategory(Long categoryId, Pageable pageable);
}
