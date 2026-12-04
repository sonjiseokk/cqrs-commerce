package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    // 카테고리 ID 로 상품 조회
    List<ProductDocument> findByCategoriesId(Long categoryId);

    // 최신 상품 조회 (createdAt 내림차순)
    List<ProductDocument> findByOrderByCreatedAtDesc(Pageable pageable);

    // 인기 상품 조회 (viewCount + purchaseCount 기반)
    @Query("{ $sort: { viewCount: -1, purchaseCount: -1 } }")
    List<ProductDocument> findTopByOrderByViewCountDescPurchaseCountDesc(Pageable pageable);

    // 카테고리별 최신 상품 조회
    List<ProductDocument> findByCategoriesIdOrderByCreatedAtDesc(Long categoryId, Pageable pageable);

    // 카테고리별 인기 상품 조회
    @Query("{ 'categories.id': ?0, $sort: { viewCount: -1, purchaseCount: -1 } }")
    List<ProductDocument> findByCategoryIdOrderByViewCountDescPurchaseCountDesc(Long categoryId, Pageable pageable);
}