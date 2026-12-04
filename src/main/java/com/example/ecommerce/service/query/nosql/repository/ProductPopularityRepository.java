package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductPopularityDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductPopularityRepository extends MongoRepository<ProductPopularityDocument, Long> {

    /**
     * 인기순으로 Product 조회 (가중치 기반 점수 내림차순)
     */
    @Query("{ 'status': { $ne: 'DELETED' } }")
    Page<ProductPopularityDocument> findAllByStatusNotDeleted(Pageable pageable);

    /**
     * 조회 수 기준 상위 N 개 Product 조회
     */
    List<ProductPopularityDocument> findTop10ByOrderByViewCountDesc(Pageable pageable);

    /**
     * 판매량 기준 상위 N 개 Product 조회
     */
    List<ProductPopularityDocument> findTop10ByOrderBySaleCountDesc(Pageable pageable);

    /**
     * 평점 기준 상위 N 개 Product 조회
     */
    List<ProductPopularityDocument> findTop10ByOrderByAverageRatingDesc(Pageable pageable);

    /**
     * 인기 점수 기준 상위 N 개 Product 조회
     */
    @Query("{ 'status': { $ne: 'DELETED' } }")
    List<ProductPopularityDocument> findTop10ByPopularityScore(Pageable pageable);

    /**
     * 특정 Product 의 인기 정보 조회
     */
    ProductPopularityDocument findByProductId(Long productId);

    /**
     * 특정 Product 의 조회수 증가
     */
    void incrementViewCount(Long productId);

    /**
     * 특정 Product 의 판매량 증가
     */
    void incrementSaleCount(Long productId);
}
