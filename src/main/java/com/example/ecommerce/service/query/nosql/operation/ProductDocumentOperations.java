package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductDocumentOperations {
    ProductDocument findProductDocumentWithReferences(Long productId);

    List<ProductDocument> findNewProducts(int limit);

    List<ProductDocument> findPopularProducts(int limit);

    Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);

}
