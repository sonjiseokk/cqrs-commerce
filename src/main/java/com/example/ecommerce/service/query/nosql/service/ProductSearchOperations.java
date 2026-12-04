package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 인기 상품 조회: status=ACTIVE 필터, rating.average desc 정렬.
     */
    Page<ProductDocument> searchPopularProducts(ProductQuery.PopularProducts query);

    /**
     * 최신 상품 조회: status=ACTIVE 필터, createdAt desc 정렬.
     */
    Page<ProductDocument> searchLatestProducts(ProductQuery.LatestProducts query);

    /**
     * 카테고리별 상품 조회: categories.id = categoryId, status=ACTIVE 필터.
     */
    Page<ProductDocument> searchCategoryProducts(ProductQuery.CategoryProducts query);
}
