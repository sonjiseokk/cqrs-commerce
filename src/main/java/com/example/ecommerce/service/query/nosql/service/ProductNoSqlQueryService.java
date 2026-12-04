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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductNoSqlQueryService implements ProductQueryHandler {
    private static final int TOP_N = 5;
    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 50;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");
    private static final Map<String, String> SORT_FIELD_WHITELIST = Map.of(
            "created_at", "createdAt",
            "createdAt", "createdAt",
            "price", "price.basePrice",
            "name", "name"
    );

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
        return getNewProducts(TOP_N);
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        return getPopularProducts(TOP_N);
    }

    public List<ProductDto.ProductSummary> getNewProducts(int limit) {
        int clampedLimit = clampLimit(limit);
        return productSearchOperations.findNewProducts(clampedLimit).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    public List<ProductDto.ProductSummary> getPopularProducts(int limit) {
        int clampedLimit = clampLimit(limit);
        return productSearchOperations.findPopularProducts(clampedLimit).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    public ProductResponse.CategoryProducts getCategoryProducts(
            Long categoryId, boolean includeSubcategories, PaginationDto.PaginationRequest request) {
        CategoryDocument category = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("CategoryDocument", categoryId));

        List<Long> categoryIds = includeSubcategories
                ? collectCategoryIdsWithSubcategories(categoryId)
                : List.of(categoryId);

        int page = Math.max(1, request.getPage());
        int size = Math.max(MIN_PAGE_SIZE, Math.min(MAX_PAGE_SIZE, request.getSize()));
        Sort sort = parseSort(request.getSort());
        Pageable pageable = PageRequest.of(page - 1, size, sort);

        Page<ProductDocument> productPage = productSearchOperations.findProductsByCategoryIds(categoryIds, pageable);

        List<ProductDto.ProductSummary> items = productPage.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) productPage.getTotalElements())
                .totalPages((int) productPage.getTotalPages())
                .currentPage(productPage.getNumber() + 1)
                .perPage(pageable.getPageSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(productNoSqlMapper.toCategoryDetailDto(category))
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    private int clampLimit(int limit) {
        return Math.max(MIN_LIMIT, Math.min(MAX_LIMIT, limit));
    }

    /**
     * 루트 카테고리를 포함한 하위 카테고리 ID 전체를 BFS로 수집한다.
     * visited Set으로 사이클(무한 루프)을 방지한다.
     */
    private List<Long> collectCategoryIdsWithSubcategories(Long rootCategoryId) {
        Set<Long> visited = new HashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(rootCategoryId);
        visited.add(rootCategoryId);

        while (!queue.isEmpty()) {
            Long currentId = queue.poll();
            for (CategoryDocument child : categoryDocumentRepository.findByParentId(currentId)) {
                if (visited.add(child.getId())) {
                    queue.add(child.getId());
                }
            }
        }

        return new ArrayList<>(visited);
    }

    /**
     * sort 파라미터(field:direction)를 whitelist 기반으로 파싱한다.
     * field 또는 direction이 whitelist에 없으면 기본값(createdAt desc)으로 폴백한다.
     */
    private Sort parseSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return DEFAULT_SORT;
        }

        String[] parts = sortParam.split(":");
        String field = parts[0].trim();
        String direction = parts.length > 1 ? parts[1].trim() : "desc";

        String property = SORT_FIELD_WHITELIST.get(field);
        if (property == null) {
            log.warn("Unsupported sort field [{}]. Falling back to default sort [{}].", sortParam, DEFAULT_SORT);
            return DEFAULT_SORT;
        }

        if ("asc".equalsIgnoreCase(direction)) {
            return Sort.by(Sort.Direction.ASC, property);
        }
        if ("desc".equalsIgnoreCase(direction)) {
            return Sort.by(Sort.Direction.DESC, property);
        }

        log.warn("Unsupported sort direction [{}]. Falling back to default sort [{}].", sortParam, DEFAULT_SORT);
        return DEFAULT_SORT;
    }
}
