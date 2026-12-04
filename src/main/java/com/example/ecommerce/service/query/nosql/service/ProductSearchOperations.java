package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    // 인기 상품 조회
    Page<ProductDocument> findPopularProducts(Pageable pageable);

    // 최신 상품 조회
    Page<ProductDocument> findNewestProducts(Pageable pageable);

    // 카테고리별 상품 조회
    Page<ProductDocument> findByCategoryId(Long categoryId, Pageable pageable);
}
