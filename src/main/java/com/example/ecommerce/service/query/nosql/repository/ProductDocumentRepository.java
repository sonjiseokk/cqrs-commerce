package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    @Query(value = "{}", sort = "{ 'rating.count': -1 }", limit = 5)
    List<ProductDocument> findTop5ByOrderByRatingCountDesc();

    @Query(value = "{}", sort = "{ 'createdAt': -1 }", limit = 5)
    List<ProductDocument> findTop5ByOrderByCreatedAtDesc();

    @Query(value = "{ 'categories': { $elemMatch: { id: ?0 } } }", sort = "{ 'createdAt': -1 }")
    List<ProductDocument> findByCategoryId(Long categoryId);
}