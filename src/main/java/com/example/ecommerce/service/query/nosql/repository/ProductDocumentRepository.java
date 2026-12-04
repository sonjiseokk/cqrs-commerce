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

    @Query(value = "{}", fields = "{}")
    Page<ProductDocument> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query(value = "{}", fields = "{}")
    List<ProductDocument> findTop10ByOrderByRatingCountDesc();

    @Query(value = "{\"categories.id\": ?0}", fields = "{}")
    Page<ProductDocument> findByCategoryId(Long categoryId, Pageable pageable);
}