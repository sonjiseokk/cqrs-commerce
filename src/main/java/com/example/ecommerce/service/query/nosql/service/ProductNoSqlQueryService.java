package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.BrandDocument;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.SellerDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductNoSqlQueryService implements ProductQueryHandler {
    private final ProductDocumentOperations productDocumentOperations;
    private final SellerDocumentRepository sellerDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final BrandDocumentRepository brandDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final CategoryDocumentRepository categoryDocumentRepository;

    @Override
    public ProductResponse.GetProductList getProducts(ProductQuery.ListProducts query) {
        Page<ProductDocument> productDocuments = productSearchOperations.searchProductsByConditions(query);

        List<ProductDto.ProductSummary> productSummaries = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        long totalItems = productDocuments.getTotalElements();
        int totalPages = productDocuments.getTotalPages();
        int currentPage = productDocuments.getNumber() + 1;
        int perPage = productDocuments.getNumberOfElements();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(currentPage)
                .perPage(perPage)
                .build();

        return ProductResponse.GetProductList.builder()
                .items(productSummaries)
                .pagination(paginationInfo)
                .build();
    }

    @Override
    public ProductDto.ProductDetail getProduct(ProductQuery.GetProduct query) {
        Long productId = query.getProductId();

        // MongoDB에서 상품 정보 조회 (Aggregation을 이용한 단일 쿼리로 조인)
        ProductDocument productDocument = productDocumentOperations.findProductDocumentWithReferences(productId);

        // 없는 경우 예외 처리
        if (productDocument == null) {
            throw new ResourceNotFoundException("product", productId);
        }

        // MongoDB에서 Seller 정보 조회
        SellerDocument sellerDocument = sellerDocumentRepository.findById(productDocument.getSeller().getId()).orElseThrow(
                () -> new ResourceNotFoundException("SellerDocument", productDocument.getSeller().getId())
        );

        // MongoDB에서 Brand 정보 조회
        BrandDocument brandDocument = brandDocumentRepository.findById(productDocument.getBrand().getId()).orElseThrow(
                () -> new ResourceNotFoundException("SellerDocument", productDocument.getBrand().getId())
        );

        return productNoSqlMapper.toProductDetailDto(productDocument, sellerDocument, brandDocument);

    }

    @Override
    public List<ProductDto.ProductSummary> getNewProducts() {
        List<ProductDocument> productDocuments = productSearchOperations.findNewProducts();

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        List<ProductDocument> productDocuments = productSearchOperations.findPopularProducts();

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 카테고리별 상품 조회 (NoSQL 전용, 공용 인터페이스에 노출하지 않음)
     * RDB 참조 구현과 동등하게 부모 + 직계 자식 카테고리만 수집한다.
     * (RDB의 includeSubCategories=false → null 반환 버그는 복제하지 않는다)
     */
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        CategoryDto.Detail categoryDetail = productNoSqlMapper.toCategoryDetailDto(categoryDocument);

        // 카테고리 ID 수집: 자기 ID + 직계 자식 ID (RDB 동등)
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryDocument.getId());
        if (query.isIncludeSubCategories()) {
            categoryDocumentRepository.findByParentId(categoryDocument.getId())
                    .forEach(child -> categoryIds.add(child.getId()));
        }

        Pageable pageable = query.getRequest().toPageable();
        Page<ProductDocument> productDocuments = productSearchOperations.findByCategoryIds(categoryIds, pageable);

        List<ProductDto.ProductSummary> productSummaries = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) productDocuments.getTotalElements())
                .totalPages(productDocuments.getTotalPages())
                .currentPage(productDocuments.getNumber() + 1)
                .perPage(productDocuments.getNumberOfElements())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(productSummaries)
                .pagination(paginationInfo)
                .build();
    }
}
