package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    /**
     * 최신 상품 조회: 특정 상태(status)를 제외하고 createdAt 내림차순, 동률 시 id 내림차순 tie-break으로 상위 5개 조회
     */
    List<ProductDocument> findTop5ByStatusNotOrderByCreatedAtDescIdDesc(String status);

    /**
     * 인기 상품 조회: 특정 상태(status)를 제외하고 리뷰 수(rating.count) 내림차순, 동률 시 id 내림차순 tie-break으로 상위 5개 조회
     */
    List<ProductDocument> findTop5ByStatusNotOrderByRating_CountDescIdDesc(String status);
}