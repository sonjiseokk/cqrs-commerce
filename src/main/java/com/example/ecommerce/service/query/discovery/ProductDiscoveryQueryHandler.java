package com.example.ecommerce.service.query.discovery;

import com.example.ecommerce.service.dto.ProductDto;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * NoSQL(discovery) 전용 상품 조회 인터페이스.
 * 기존 {@code ProductQueryHandler}(rdb/nosql 공용)를 확장하지 않고,
 * 인기/최신 상품 조회 경로를 분리하기 위한 별도 계약이다.
 */
public interface ProductDiscoveryQueryHandler {

    /** 인기 상품 조회 (리뷰 보유 상품, rating.count 내림차순 타이브레이커 포함, limit 5 고정) */
    List<ProductDto.ProductSummary> getPopularProducts(ProductDiscoveryQuery.GetPopularProducts query);

    /** 최신 상품 조회 (createdAt 내림차순 타이브레이커 포함, limit 5 고정) */
    List<ProductDto.ProductSummary> getNewProducts(ProductDiscoveryQuery.GetNewProducts query);

    /** 카테고리별 상품 조회 (직접 하위 카테고리 옵션, 정렬 화이트리스트 + id 타이브레이커 페이징) */
    Page<ProductDto.ProductSummary> getCategoryProducts(ProductDiscoveryQuery.GetCategoryProducts query);
}