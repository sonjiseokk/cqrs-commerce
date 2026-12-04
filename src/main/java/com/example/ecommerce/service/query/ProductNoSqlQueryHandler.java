package com.example.ecommerce.service.query;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;

/**
 * NoSQL(MongoDB) 전용 상품 조회 핸들러.
 * <p>
 * {@link ProductQueryHandler}의 no-arg 스텁(getNewProducts/getPopularProducts, 메인페이지 전용)과
 * 이름 충돌을 피하기 위해 narrow 인터페이스로 분리했다.
 * 정렬은 API별로 고정되어 있어 요청의 sort 파라미터는 무시된다.
 */
public interface ProductNoSqlQueryHandler {

    /**
     * 인기 상품 목록 조회 (리뷰 수 기준 내림차순, 리뷰 없는 상품 제외)
     */
    ProductResponse.GetProductList getPopularProductList(PaginationDto.PaginationRequest request);

    /**
     * 최신 상품 목록 조회 (생성일 기준 내림차순)
     */
    ProductResponse.GetProductList getNewProductList(PaginationDto.PaginationRequest request);
}