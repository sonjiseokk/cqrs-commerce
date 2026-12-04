package com.example.ecommerce.service.query;

import com.example.ecommerce.controller.dto.ProductResponse;

/**
 * NoSQL(MongoDB) 기반 상품 브라우징 조회(인기/최신/카테고리별) 전용 Query Handler.
 * <p>
 * 기존 {@link ProductQueryHandler}는 RDB/NoSQL 이중 구현체를 가지므로,
 * NoSQL 전용 브라우징 API는 별도 핸들러로 분리하여 RDB 구현체의 간섭 없이 동작하도록 한다.
 */
public interface ProductBrowseQueryHandler {
    ProductResponse.GetProductList getPopularProducts(ProductQuery.PopularProducts query);

    ProductResponse.GetProductList getLatestProducts(ProductQuery.LatestProducts query);

    ProductResponse.GetProductList getCategoryProducts(ProductQuery.CategoryProducts query);
}