package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 최신 상품 TOP 5 조회 (createdAt desc, id desc / status != DELETED)
     */
    List<ProductDocument> findNewProducts();

    /**
     * 인기 상품 TOP 5 조회 (리뷰 수 rating.count desc, id desc / 리뷰 없는 상품 제외, status != DELETED)
     */
    List<ProductDocument> findPopularProducts();
}
