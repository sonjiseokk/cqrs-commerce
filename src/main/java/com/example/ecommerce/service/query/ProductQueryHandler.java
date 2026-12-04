package com.example.ecommerce.service.query;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.ProductDto;

public interface ProductQueryHandler {
    ProductResponse.GetProductList getProducts(ProductQuery.ListProducts query);

    ProductDto.ProductDetail getProduct(ProductQuery.GetProduct query);

    ProductResponse.GetProductList getPopularProducts(ProductQuery.PopularProducts query);

    ProductResponse.GetProductList getNewProducts(ProductQuery.NewProducts query);

    ProductResponse.CategoryProducts getProductsByCategory(ProductQuery.CategoryProducts query);
}
