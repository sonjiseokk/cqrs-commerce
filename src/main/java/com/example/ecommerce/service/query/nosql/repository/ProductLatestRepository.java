package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductLatestDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductLatestRepository extends MongoRepository<ProductLatestDocument, Long> {

    /**
     * 등록일 기준 최신순 Product 조회
     */
    Page<ProductLatestDocument> findByStatusNotOrderByCreatedAtDesc(String status, Pageable pageable);

    /**
     * 수정일 기준 최신순 Product 조회
     */
    Page<ProductLatestDocument> findByStatusNotOrderByUpdatedAtDesc(String status, Pageable pageable);

    /**
     * 등록일 기준 상위 N 개 Product 조회
     */
    List<ProductLatestDocument> findTop10ByOrderByCreatedAtDesc(Pageable pageable);

    /**
     * 수정일 기준 상위 N 개 Product 조회
     */
    List<ProductLatestDocument> findTop10ByOrderByUpdatedAtDesc(Pageable pageable);

    /**
     * 특정 Product 의 최신 정보 조회
     */
    ProductLatestDocument findByProductId(Long productId);
}
