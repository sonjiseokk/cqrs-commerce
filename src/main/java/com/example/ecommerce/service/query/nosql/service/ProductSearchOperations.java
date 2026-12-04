package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import org.springframework.data.domain.Page;

public interface ProductSearchOperations {

    Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts query);

    Page<ProductDocument> findPopularProducts(ProductQuery.PopularProducts query);

    Page<ProductDocument> findLatestProducts(ProductQuery.LatestProducts query);

    Page<ProductDocument> findProductsByCategory(ProductQuery.CategoryProducts query);
}