package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {
    List<ProductDocument> findTop5ByStatusNotOrderByCreatedAtDescIdDesc(String status);

    Page<ProductDocument> findByStatusNotAndRating_CountGreaterThan(String status, int minCount, Pageable pageable);

    Page<ProductDocument> findByCategories_IdInAndStatusNot(Collection<Long> categoryIds, String status, Pageable pageable);
}