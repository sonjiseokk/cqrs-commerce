package com.example.ecommerce.service.query;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;

import java.util.List;

public interface ProductQueryHandler {
    ProductResponse.GetProductList getProducts(ProductQuery.ListProducts query);

    ProductDto.ProductDetail getProduct(ProductQuery.GetProduct query);

    List<ProductDto.ProductSummary> getNewProducts();

    List<ProductDto.ProductSummary> getPopularProducts();

    /** 인기 상품 목록 조회 (NoSQL) */
    ProductResponse.GetProductList getPopularProductList(PaginationDto.PaginationRequest pagination);

    /** 최신 상품 목록 조회 (NoSQL) */
    ProductResponse.GetProductList getLatestProductList(PaginationDto.PaginationRequest pagination);

    /** 카테고리별 상품 목록 조회 (NoSQL) */
    ProductResponse.GetProductList getProductsByCategory(Long categoryId, PaginationDto.PaginationRequest pagination);
}
