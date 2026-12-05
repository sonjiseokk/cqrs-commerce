package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.CategoryQuery;

import java.util.List;

public interface ProductNoSqlQueryHandler {
    List<ProductDto.ProductSummary> getPopularProducts();

    List<ProductDto.ProductSummary> getNewProducts();

    ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query);
}
