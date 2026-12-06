package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;

/**
 * NoSQL(MongoDB) 전용 상품 조회 포트.
 * ProductNoSqlQueryService가 구현하며 인기/최신/카테고리별 조회 API에만 사용된다.
 * 기존 RDB 기반 조회 라우팅(@Primary)에는 영향을 주지 않는다.
 */
public interface ProductNoSqlQueryHandler {

    /**
     * 인기 상품을 조회한다. rating.count > 0 조건, rating.count DESC + id DESC 고정 정렬.
     */
    ProductResponse.GetProductList getPopularProducts(PaginationDto.PaginationRequest pagination);

    /**
     * 최신 상품을 조회한다. createdAt DESC + id DESC 고정 정렬.
     */
    ProductResponse.GetProductList getLatestProducts(PaginationDto.PaginationRequest pagination);

    /**
     * 카테고리별 상품을 조회한다. categories.id == categoryId 직속 매칭, createdAt DESC + id DESC 고정 정렬.
     */
    ProductResponse.GetProductList getProductsByCategory(Long categoryId, PaginationDto.PaginationRequest pagination);
}
