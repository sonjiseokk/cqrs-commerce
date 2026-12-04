package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 인기 상품 조회
     * - rating.average DESC, rating.count DESC 정렬
     */
    Page<ProductDocument> findPopularProducts(ProductQuery.PopularProducts query);

    /**
     * 최신 상품 조회
     * - createdAt DESC 정렬
     */
    Page<ProductDocument> findRecentProducts(ProductQuery.RecentProducts query);

    /**
     * 카테고리별 상품 조회
     * - categories._id 필터, sort 옵션(recent|popular)
     */
    Page<ProductDocument> findCategoryProducts(ProductQuery.CategoryProducts query);
}
