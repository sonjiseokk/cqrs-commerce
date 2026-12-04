package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    // 최신 상품 조회 (createdAt DESC, ACTIVE only)
    List<ProductDocument> findNewProducts(Pageable pageable);

    // 인기 상품 조회 (rating.average DESC, rating.count DESC, ACTIVE + OUT_OF_STOCK)
    List<ProductDocument> findPopularProducts(Pageable pageable);

    // 카테고리별 상품 조회 (categories.id $in categoryIds, ACTIVE + OUT_OF_STOCK, 페이징)
    Page<ProductDocument> findProductsByCategory(List<Long> categoryIds, Pageable pageable);
}