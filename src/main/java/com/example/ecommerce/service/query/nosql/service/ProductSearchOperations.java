package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    /**
     * 최신 Product 조회 (createdAt 내림차순, id 내림차순 tie-break).
     *
     * @param limit 조회할 상품 수
     * @return 최신순 ProductDocument 목록
     */
    List<ProductDocument> findNewProducts(int limit);

    /**
     * 인기 Product 조회 (리뷰 수 기준 = rating.count 내림차순, 동점 시 rating.average 내림차순, id 내림차순 tie-break).
     * rating이 null인 문서는 count=0으로 취급되어 자연히 하단에 배치된다.
     *
     * @param limit 조회할 상품 수
     * @return 인기순 ProductDocument 목록
     */
    List<ProductDocument> findPopularProducts(int limit);

    /**
     * 카테고리 ID 목록에 속하는 Product 조회 (페이징 지원).
     * products 컬렉션의 중첩 스키마 경로(categories._id)를 기준으로 필터링한다.
     *
     * @param categoryIds 조회할 카테고리 ID 목록 (부모 + 자식 포함)
     * @param pageable 페이징/정렬 정보
     * @return 페이징된 ProductDocument 결과
     */
    Page<ProductDocument> findProductsByCategory(List<Long> categoryIds, Pageable pageable);
}
