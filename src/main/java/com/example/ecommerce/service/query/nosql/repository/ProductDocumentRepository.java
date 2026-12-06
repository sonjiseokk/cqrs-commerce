package com.example.ecommerce.service.query.nosql.repository;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    /**
     * 지정한 상태가 아닌 상품 목록을 페이지네이션으로 조회한다.
     * <p>
     * DELETED 상품을 제외하기 위해 사용된다.
     */
    Page<ProductDocument> findByStatusNot(String status, Pageable pageable);

    /**
     * 지정한 카테고리에 속하고 지정한 상태가 아닌 상품 목록을 페이지네이션으로 조회한다.
     * <p>
     * 임베디드 categories의 id로 매칭하며 DELETED 상품을 제외한다.
     */
    Page<ProductDocument> findByCategoriesIdAndStatusNot(Long categoryId, String status, Pageable pageable);
}