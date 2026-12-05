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

    /**
     * 카테고리 ID 목록에 속한 상품 문서를 페이징 조회한다.
     * - ProductDocument.categories[].id 는 CDC(ProductCategoryDMEHandler)로 동기화된 카테고리 ID 이다.
     */
    @Query("{ 'categories.id': { $in: ?0 } }")
    Page<ProductDocument> findByCategoryIds(List<Long> categoryIds, Pageable pageable);
}