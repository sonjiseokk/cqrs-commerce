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
     * 최신 상품 상위 N개 조회 (createdAt desc, id desc)
     */
    List<ProductDocument> findNewProducts();

    /**
     * 인기 상품(리뷰 수 기준) 상위 N개 조회 (rating.count desc, id desc)
     */
    List<ProductDocument> findPopularProducts();

    /**
     * 카테고리 ID 집합에 속한 상품 페이징 조회 (status ne DELETED, categories.id in)
     */
    Page<ProductDocument> findCategoryProducts(List<Long> categoryIds, Pageable pageable);
}
