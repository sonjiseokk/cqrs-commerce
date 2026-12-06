package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    /**
     * 최신 상품 문서를 조회합니다. (createdAt DESC, id DESC tie-break)
     *
     * @param limit 조회할 상품 수
     * @return 최신 상품 문서 목록
     */
    List<ProductDocument> findNewProductDocuments(int limit);

    /**
     * 인기 상품 문서를 조회합니다. (리뷰 수 rating.count DESC)
     *
     * @param limit 조회할 상품 수
     * @return 인기 상품 문서 목록
     */
    List<ProductDocument> findPopularProductDocuments(int limit);

    /**
     * 카테고리 ID 목록에 속한 상품 문서를 페이징 조회합니다.
     *
     * @param categoryIds 카테고리 ID 목록
     * @param pageable    페이징/정렬 조건
     * @return 상품 문서 Page
     */
    Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);

}
