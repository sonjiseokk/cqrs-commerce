package com.example.ecommerce.service.query.rdb;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.repository.ProductQueryRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductMapper;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.ProductQueryHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Primary
public class ProductQueryService implements ProductQueryHandler {
    private final ProductRepository productRepository;
    private final ProductQueryRepository queryRepository;
    private final ProductMapper productMapper;
    private final ProductQueryRepository productQueryRepository;

    @Override
    public ProductResponse.GetProductList getProducts(ProductQuery.ListProducts query) {
        Page<ProductDto.ProductSummary> result = queryRepository.search(query);

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) result.getTotalElements())
                .totalPages((int) result.getTotalPages())
                .currentPage(result.getNumber())
                .perPage(result.getSize())
                .build();

        return ProductResponse.GetProductList.builder()
                .items(result.getContent())
                .pagination(paginationInfo)
                .build();
    }

    @Override
    public ProductDto.ProductDetail getProduct(ProductQuery.GetProduct query) {
        // 1. 다중 조인 단건 조회
        Product product = productQueryRepository.getProduct(query)
                .orElseThrow(() -> new ResourceNotFoundException("Product", query.getProductId()));

        // ProductDetail DTO 변환
        ProductDto.ProductDetail content = productMapper.toProductDetailDto(product);

        // 2. 관련 상품 리스트 DTO Projection 조회
        List<ProductDto.RelatedProduct> relatedProducts = productQueryRepository.getRelatedProduct(product);

        // 3. 관련 상품 리스트 Setter 주입
        content.setRelatedProducts(relatedProducts);

        return content;
    }

    // 아래 3개 API는 NoSQL(MongoDB) 기반 전용 API입니다.
    // RDB 구현체에서는 지원하지 않으며, ProductNoSqlQueryService에서 구현됩니다.

    @Override
    public ProductResponse.GetProductList getPopularProducts(ProductQuery.PopularProducts query) {
        throw new UnsupportedOperationException("인기 상품 조회는 NoSQL 전용 API입니다.");
    }

    @Override
    public ProductResponse.GetProductList getRecentProducts(ProductQuery.RecentProducts query) {
        throw new UnsupportedOperationException("최신 상품 조회는 NoSQL 전용 API입니다.");
    }

    @Override
    public ProductResponse.GetProductList getCategoryProducts(ProductQuery.CategoryProducts query) {
        throw new UnsupportedOperationException("카테고리별 상품 조회는 NoSQL 전용 API입니다.");
    }
}
