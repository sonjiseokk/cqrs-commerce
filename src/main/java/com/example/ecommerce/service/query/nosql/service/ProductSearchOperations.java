package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 인기 Product 조회 (rating.average desc, rating.count desc)
     */
    Page<ProductDocument> findPopularProducts(ProductQuery.GetPopularProducts query);

    /**
     * 최신 Product 조회 (createdAt desc)
     */
    Page<ProductDocument> findRecentProducts(ProductQuery.GetRecentProducts query);

    /**
     * 카테고리별 Product 조회 (categories.id 일치, createdAt desc)
     */
    Page<ProductDocument> findProductsByCategory(ProductQuery.GetProductsByCategory query);
}
