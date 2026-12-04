package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    List<ProductDocument> findPopularProducts(int limit);

    List<ProductDocument> findLatestProducts(int limit);

    Page<ProductDocument> findProductsByCategory(Long categoryId, Pageable pageable);
}
