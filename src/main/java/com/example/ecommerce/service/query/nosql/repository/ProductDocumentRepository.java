package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    @Query("{ 'rating.count': { $gt: 0 }, status: 'ACTIVE' }")
    List<ProductDocument> findPopularProducts(int limit);

    @Query("{ status: 'ACTIVE' }")
    List<ProductDocument> findLatestProducts(int limit);

    @Query("{ 'categories.id': ?0, status: 'ACTIVE' }")
    List<ProductDocument> findByCategoryId(Long categoryId, int limit);
}