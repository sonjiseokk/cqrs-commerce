package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 인기 상품 조회 (MongoDB)
     * - rating.average DESC, rating.count DESC
     */
    Page<ProductDocument> searchPopularProducts(ProductQuery.PopularProducts query);

    /**
     * 최신 상품 조회 (MongoDB)
     * - createdAt DESC
     */
    Page<ProductDocument> searchLatestProducts(ProductQuery.LatestProducts query);

    /**
     * 카테고리별 상품 조회 (MongoDB)
     * - categories.id IN [categoryIds]
     */
    Page<ProductDocument> searchCategoryProducts(ProductQuery.CategoryProducts query, java.util.List<Long> categoryIds);
}
