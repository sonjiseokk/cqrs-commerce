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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    private static final int NEW_PRODUCTS_LIMIT = 5;
    private static final int POPULAR_PRODUCTS_LIMIT = 5;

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
        List<ProductDocument> productDocuments = productSearchOperations.findNewProducts(NEW_PRODUCTS_LIMIT);

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        List<ProductDocument> productDocuments = productSearchOperations.findPopularProducts(POPULAR_PRODUCTS_LIMIT);

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 카테고리별 상품 조회 (NoSQL)
     * includeSubCategories=true 인 경우 하위 카테고리까지 포함하여 조회한다.
     */
    public ProductResponse.CategoryProducts getProductsByCategory(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 조회 대상 카테고리 ID 수집
        List<Long> categoryIds;
        if (query.isIncludeSubCategories()) {
            categoryIds = collectCategoryIdsWithChildren(categoryDocument);
        } else {
            categoryIds = List.of(categoryId);
        }

        Pageable pageable = query.getRequest().toPageable();
        Page<ProductDocument> productDocuments = productSearchOperations.findProductsByCategoryIds(categoryIds, pageable);

        List<ProductDto.ProductSummary> productSummaries = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) productDocuments.getTotalElements())
                .totalPages(productDocuments.getTotalPages())
                .currentPage(productDocuments.getNumber() + 1)
                .perPage(productDocuments.getSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(toCategoryDetail(categoryDocument))
                .items(productSummaries)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 카테고리 + 하위 카테고리 ID를 재귀적으로 수집 (children 필드 기반, 무한 루프 방지)
    private List<Long> collectCategoryIdsWithChildren(CategoryDocument categoryDocument) {
        Set<Long> collectedIds = new HashSet<>();
        collectChildIds(categoryDocument, collectedIds);
        return new ArrayList<>(collectedIds);
    }

    private void collectChildIds(CategoryDocument categoryDocument, Set<Long> collectedIds) {
        if (categoryDocument == null || categoryDocument.getId() == null || !collectedIds.add(categoryDocument.getId())) {
            return;
        }

        if (categoryDocument.getChildren() != null) {
            for (CategoryDocument.ChildCategory child : categoryDocument.getChildren()) {
                if (child == null || child.getId() == null || collectedIds.contains(child.getId())) {
                    continue;
                }
                collectedIds.add(child.getId());
                categoryDocumentRepository.findById(child.getId())
                        .ifPresent(childDocument -> collectChildIds(childDocument, collectedIds));
            }
        }
    }

    // CategoryDocument를 CategoryDto.Detail로 변환
    private CategoryDto.Detail toCategoryDetail(CategoryDocument categoryDocument) {
        CategoryDto.Detail.DetailBuilder builder = CategoryDto.Detail.builder()
                .id(categoryDocument.getId())
                .name(categoryDocument.getName())
                .slug(categoryDocument.getSlug())
                .description(categoryDocument.getDescription())
                .level(categoryDocument.getLevel())
                .imageUrl(categoryDocument.getImageUrl());

        if (categoryDocument.getParent() != null) {
            builder.parent(CategoryDto.ParentCategory.builder()
                    .id(categoryDocument.getParent().getId())
                    .name(categoryDocument.getParent().getName())
                    .slug(categoryDocument.getParent().getSlug())
                    .build());
        }

        return builder.build();
    }
}
