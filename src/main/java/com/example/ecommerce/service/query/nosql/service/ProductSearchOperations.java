package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    Page<ProductDocument> findLatestProducts(Pageable pageable);

    Page<ProductDocument> findPopularProducts(Pageable pageable);

    Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable);
}
