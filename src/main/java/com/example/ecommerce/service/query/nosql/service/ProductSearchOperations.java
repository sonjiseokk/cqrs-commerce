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
     * 최신 상품 조회 (createdAt DESC, 상위 5개)
     */
    List<ProductDocument> findNewProducts();

    /**
     * 인기 상품 조회 (rating.count DESC, 상위 5개, null 제외)
     */
    List<ProductDocument> findPopularProducts();

    /**
     * 카테고리별 상품 조회 (categories.id 매칭, 페이징)
     */
    Page<ProductDocument> findProductsByCategory(Long categoryId, Pageable pageable);
}
