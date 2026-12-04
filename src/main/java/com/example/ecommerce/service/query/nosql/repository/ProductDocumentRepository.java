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

    // 인기 Product 조회 (viewCount + salesCount 기반)
    @Query("{ 'status': 'ACTIVE', $or: [{ 'viewCount': { $exists: true, $ne: null } }, { 'salesCount': { $exists: true, $ne: null } }] }")
    Page<ProductDocument> findPopularProducts(Pageable pageable);

    // 최신 Product 조회 (createdAt 기준 내림차순)
    List<ProductDocument> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    // 카테고리별 Product 조회
    List<ProductDocument> findByCategoriesId(Long categoryId, Pageable pageable);

    // 카테고리별 Product 조회 (페이징 지원)
    Page<ProductDocument> findByCategoriesIdAndStatus(Long categoryId, String status, Pageable pageable);
}