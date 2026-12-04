package com.example.ecommerce.service.query;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.ProductDto;

import java.util.List;

public interface ProductQueryHandler {
    ProductResponse.GetProductList getProducts(ProductQuery.ListProducts query);

    ProductDto.ProductDetail getProduct(ProductQuery.GetProduct query);

    ProductResponse.GetProductList getPopularProducts(ProductQuery.PopularProducts query);

    ProductResponse.GetProductList getRecentProducts(ProductQuery.RecentProducts query);

    ProductResponse.GetProductList getCategoryProducts(ProductQuery.CategoryProducts query);
}
