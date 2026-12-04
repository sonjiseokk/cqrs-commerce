package com.example.ecommerce.service.query;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.ProductDto;

import java.util.List;

/**
 * NoSQL(MongoDB) 기반 Product 조회 전용 핸들러.
 * 기존 ProductQueryHandler(RDB @Primary)와 분리하여 NoSQL 전용 엔드포인트에서 사용.
 */
public interface ProductNoSqlQueryHandler {

    /**
     * 인기 상품 조회 (리뷰 수 + 평점 기준 정렬).
     * 정렬: rating.count DESC, rating.average DESC tie-break
     */
    List<ProductDto.ProductSummary> getPopularProducts(int limit);

    /**
     * 최신 상품 조회 (생성일 역순).
     * 정렬: createdAt DESC, _id DESC tie-break
     */
    List<ProductDto.ProductSummary> getNewProducts(int limit);

    /**
     * 카테고리별 상품 조회 (하위 카테고리 포함 옵션).
     * categories.id IN (수집된 카테고리 ID 목록) 매칭
     */
    ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query);
}
