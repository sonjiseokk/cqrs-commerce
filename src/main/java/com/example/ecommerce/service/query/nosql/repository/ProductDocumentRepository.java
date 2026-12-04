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

    // 최신 상품 조회 (createdAt 기준 내림차순)
    List<ProductDocument> findByOrderByCreatedAtDesc(Pageable pageable);

    // 인기 상품 조회 (viewCount + salesCount * 10 + rating * 100 점수 기반)
    @Query("{ $or: [{ 'viewCount': { $gte: ?0 } }, { 'salesCount': { $gte: ?0 } }, { 'rating.average': { $gte: ?0 } }] }")
    List<ProductDocument> findByPopularityScore(Long threshold, Pageable pageable);

    // 카테고리별 상품 조회
    List<ProductDocument> findByCategoriesId(Long categoryId, Pageable pageable);

    // 카테고리 슬러그로 상품 조회
    List<ProductDocument> findByCategoriesSlug(String categorySlug, Pageable pageable);

    // 전체 상품 수 조회 (인기 상품 순위 계산용)
    long countBy();
}