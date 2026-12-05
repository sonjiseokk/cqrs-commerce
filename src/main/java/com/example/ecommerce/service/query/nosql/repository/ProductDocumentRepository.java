package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    /**
     * 카테고리 ID 목록에 속한 상품 조회 (ProductDocument.categories.id 매칭)
     */
    Page<ProductDocument> findByCategories_IdIn(Collection<Long> categoryIds, Pageable pageable);
}