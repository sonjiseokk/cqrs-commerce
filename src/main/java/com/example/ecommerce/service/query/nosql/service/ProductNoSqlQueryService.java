package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
        List<ProductDocument> productDocuments = productDocumentOperations.findNewProducts(5);

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        List<ProductDocument> productDocuments = productDocumentOperations.findPopularProducts(5);

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    public ProductResponse.CategoryProducts getCategoryProducts(Long categoryId, Boolean includeSubcategories, Pageable pageable) {
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        List<Long> categoryIds = Boolean.TRUE.equals(includeSubcategories)
                ? collectCategoryIdsWithSubcategories(categoryDocument)
                : List.of(categoryId);

        Page<ProductDocument> productPage = productDocumentOperations.findProductsByCategoryIds(categoryIds, pageable);

        List<ProductDto.ProductSummary> items = productPage.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        long totalItems = productPage.getTotalElements();
        int totalPages = productPage.getTotalPages();
        int currentPage = productPage.getNumber() + 1;
        int perPage = productPage.getNumberOfElements();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(currentPage)
                .perPage(perPage)
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(productNoSqlMapper.toCategoryDetailDto(categoryDocument))
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    /**
     * 카테고리 문서의 children[]을 BFS로 순회하여 해당 카테고리 + 하위 카테고리 ID를 수집한다.
     * visited Set으로 중복(사이클)을 방지한다.
     */
    private List<Long> collectCategoryIdsWithSubcategories(CategoryDocument categoryDocument) {
        Set<Long> visited = new HashSet<>();
        List<Long> categoryIds = new ArrayList<>();
        Deque<Long> queue = new ArrayDeque<>();

        if (categoryDocument.getId() != null) {
            queue.add(categoryDocument.getId());
        }
        if (categoryDocument.getChildren() != null) {
            for (CategoryDocument.ChildCategory child : categoryDocument.getChildren()) {
                if (child != null && child.getId() != null) {
                    queue.add(child.getId());
                }
            }
        }

        while (!queue.isEmpty()) {
            Long categoryId = queue.poll();
            if (visited.add(categoryId)) {
                categoryIds.add(categoryId);
            }
        }

        return categoryIds;
    }
}
