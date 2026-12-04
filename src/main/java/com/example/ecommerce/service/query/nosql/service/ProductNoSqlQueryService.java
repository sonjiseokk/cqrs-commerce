package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.ProductNoSqlQueryHandler;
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
public class ProductNoSqlQueryService implements ProductQueryHandler, ProductNoSqlQueryHandler {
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
        return getNewProducts(5);
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        return getPopularProducts(5);
    }

    // ------------------------- NoSQL 전용 조회 (ProductNoSqlQueryHandler) -------------------------

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 50);

        List<ProductDocument> documents = productSearchOperations.findPopularProducts(safeLimit);

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getNewProducts(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 50);

        List<ProductDocument> documents = productSearchOperations.findNewProducts(safeLimit);

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 하위 카테고리 ID 수집 (BFS)
        List<Long> categoryIds = collectAllCategoryIds(categoryId, query.isIncludeSubCategories());

        // 상품 조회
        Pageable pageable = query.getRequest().toPageable();
        Page<ProductDocument> productDocuments = productSearchOperations.findProductsByCategory(categoryIds, pageable);

        // DTO 변환
        List<ProductDto.ProductSummary> items = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) productDocuments.getTotalElements())
                .totalPages(productDocuments.getTotalPages())
                .currentPage(productDocuments.getNumber() + 1)
                .perPage(productDocuments.getNumberOfElements())
                .build();

        // 카테고리 정보
        CategoryDto.Detail categoryDetail = productNoSqlMapper.toCategoryDetailDto(categoryDocument);

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    // -----------------------------------------Helper Method----------------------------------------------

    /**
     * BFS로 부모 카테고리 + 모든 하위 카테고리 ID를 수집.
     * CategoryDocument.children은 1단계만 저장하므로 parent.id 기반 반복 조회로 전체 후손을 수집한다.
     */
    private List<Long> collectAllCategoryIds(Long rootCategoryId, boolean includeSubCategories) {
        if (!includeSubCategories) {
            return List.of(rootCategoryId);
        }

        List<Long> allIds = new ArrayList<>();
        allIds.add(rootCategoryId);

        List<Long> currentLevel = List.of(rootCategoryId);
        while (!currentLevel.isEmpty()) {
            List<CategoryDocument> children = categoryDocumentRepository.findByParentIdIn(currentLevel);
            if (children.isEmpty()) {
                break;
            }
            List<Long> childIds = children.stream()
                    .map(CategoryDocument::getId)
                    .toList();
            allIds.addAll(childIds);
            currentLevel = childIds;
        }

        return allIds;
    }
}
