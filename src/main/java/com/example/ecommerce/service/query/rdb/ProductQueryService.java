package com.example.ecommerce.service.query.rdb;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.repository.ProductQueryRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.ProductQueryHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@Transactional(readOnly = true)
@RequiredArgsConstructor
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

    @Override
    public ProductResponse.GetProductList getPopularProducts(ProductQuery.PopularProducts query) {
        List<ProductDto.ProductSummary> popular = productQueryRepository.getPopularProducts();
        return toGetProductList(popular, query.getPagination());
    }

    @Override
    public ProductResponse.GetProductList getNewProducts(ProductQuery.NewProducts query) {
        List<ProductDto.ProductSummary> newest = productQueryRepository.getNewProducts();
        return toGetProductList(newest, query.getPagination());
    }

    @Override
    public ProductResponse.CategoryProducts getProductsByCategory(ProductQuery.CategoryProducts query) {
        CategoryQuery.CategoryProducts categoryQuery = CategoryQuery.CategoryProducts.builder()
                .categoryId(query.getCategoryId())
                .includeSubCategories(false)
                .request(query.getPagination())
                .build();

        Page<ProductDto.ProductSummary> result =
                productQueryRepository.getCategoriesProducts(List.of(query.getCategoryId()), categoryQuery);

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) result.getTotalElements())
                .totalPages(result.getTotalPages())
                .currentPage(result.getNumber() + 1)
                .perPage(result.getNumberOfElements())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .items(result.getContent())
                .pagination(paginationInfo)
                .build();
    }

    private ProductResponse.GetProductList toGetProductList(List<ProductDto.ProductSummary> items,
                                                            PaginationDto.PaginationRequest pagination) {
        int page = pagination == null ? 1 : pagination.getPage();
        int size = pagination == null ? 10 : pagination.getSize();

        Pageable pageable = PageRequest.of(Math.max(page - 1, 0), size);
        int fromIndex = (int) Math.min(pageable.getOffset(), items.size());
        int toIndex = (int) Math.min(pageable.getOffset() + size, items.size());
        List<ProductDto.ProductSummary> pageContent = items.subList(fromIndex, toIndex);

        Page<ProductDto.ProductSummary> resultPage = new PageImpl<>(pageContent, pageable, items.size());

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) resultPage.getTotalElements())
                .totalPages(resultPage.getTotalPages())
                .currentPage(resultPage.getNumber() + 1)
                .perPage(resultPage.getNumberOfElements())
                .build();

        return ProductResponse.GetProductList.builder()
                .items(resultPage.getContent())
                .pagination(paginationInfo)
                .build();
    }
}
