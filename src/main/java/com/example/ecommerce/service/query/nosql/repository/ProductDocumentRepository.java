package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    // 인기 상품 조회 (조회수 + 판매량 기반)
    @Query("{ 'status': 'ACTIVE' }")
    Page<ProductDocument> findPopularProducts(Pageable pageable);

    // 최신 상품 조회 (생성일 기준 내림차순)
    @Query("{ 'status': 'ACTIVE' }")
    Page<ProductDocument> findNewestProducts(Pageable pageable);

    // 카테고리별 상품 조회
    @Query("{ 'status': 'ACTIVE', 'categories.id': ?0 }")
    Page<ProductDocument> findByCategoryId(Long categoryId, Pageable pageable);

    // 카테고리별 상품 조회 (여러 카테고리)
    @Query("{ 'status': 'ACTIVE', 'categories.id': { $in: ?0 } }")
    Page<ProductDocument> findByCategoryIds(List<Long> categoryIds, Pageable pageable);

    // 카테고리 슬러그로 조회
    @Query("{ 'status': 'ACTIVE', 'categories.slug': ?0 }")
    Page<ProductDocument> findByCategorySlug(String categorySlug, Pageable pageable);
}