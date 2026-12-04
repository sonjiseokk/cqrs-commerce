package com.example.ecommerce.service.query;

import com.example.ecommerce.controller.dto.ProductResponse;

/**
 * NoSQL(MongoDB) 전용 카테고리 상품 조회 핸들러.
 * <p>
 * {@link CategoryQueryHandler}는 RDB 구현이 주입되고 있어,
 * NoSQL 라우팅을 위해 narrow 인터페이스로 분리했다.
 */
public interface CategoryNoSqlQueryHandler {

    /**
     * 카테고리(하위 카테고리 포함 여부 지정 가능) 상품 목록 조회
     */
    ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query);
}