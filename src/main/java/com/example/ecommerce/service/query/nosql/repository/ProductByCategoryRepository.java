package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductByCategoryDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductByCategoryRepository extends MongoRepository<ProductByCategoryDocument, String> {

    /**
     * 특정 카테고리의 Product 목록 조회
     */
    @Query("{ 'categoryId': ?0 }")
    List<ProductByCategoryDocument> findByCategoryId(Long categoryId);

    /**
     * 특정 Product 가 속한 카테고리 목록 조회
     */
    @Query("{ 'productId': ?0 }")
    List<ProductByCategoryDocument> findByProductId(Long productId);

    /**
     * 특정 카테고리의 Product 수 조회
     */
    @Query("{ 'categoryId': ?0 }")
    long countByCategoryId(Long categoryId);

    /**
     * 특정 카테고리의 Product 목록 페이징 조회
     */
    @Query("{ 'categoryId': ?0 }")
    List<ProductByCategoryDocument> findByCategoryIdWithPaging(Long categoryId, int skip, int limit);
}
