package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    List<ProductDocument> findTopNewProducts(int limit);

    List<ProductDocument> findTopPopularProducts(int limit);

    List<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);

    long countProductsByCategoryIds(List<Long> categoryIds);

}
