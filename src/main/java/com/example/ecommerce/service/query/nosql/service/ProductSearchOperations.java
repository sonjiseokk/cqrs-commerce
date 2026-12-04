package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 인기 상품 조회 - rating.count(리뷰 수) desc, rating.average desc, createdAt desc 고정 정렬.
     * status != "DELETED" 이고 rating 이 존재하는 상품만 대상.
     */
    Page<ProductDocument> findPopularProducts(Pageable pageable);

    /**
     * 최신 상품 조회 - createdAt desc, id desc 고정 정렬.
     * status != "DELETED" 인 상품만 대상.
     */
    Page<ProductDocument> findLatestProducts(Pageable pageable);

    /**
     * 카테고리별 상품 조회 - 전달받은 categoryIds 에 속하는 상품 조회.
     * status != "DELETED" 필터 적용, 정렬은 pageable 의 sort 를 따름(기본 createdAt desc).
     */
    Page<ProductDocument> findProductsByCategory(List<Long> categoryIds, Pageable pageable);
}