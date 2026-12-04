package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        return List.of();
    }

@Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        return List.of();
    }

    // -------------------------------------------------------------------------
    // NoSQL 기반 브라우즈 API (인기 / 최신 / 카테고리별)
    // - ProductQueryHandler 인터페이스 구현이 아닌 구체 타입 public 메서드
    // -------------------------------------------------------------------------

    /**
     * 인기 상품 조회 (NoSQL).
     * 정렬: rating.count desc, rating.average desc, createdAt desc (고정).
     */
    public ProductResponse.GetProductList getPopularProducts(PaginationDto.PaginationRequest pagination) {
        Pageable pageable = pagination.toPageable();
        Page<ProductDocument> docs = productSearchOperations.findPopularProducts(pageable);
        return toGetProductList(docs);
    }

    /**
     * 최신 상품 조회 (NoSQL).
     * 정렬: createdAt desc, id desc (고정).
     */
    public ProductResponse.GetProductList getLatestProducts(PaginationDto.PaginationRequest pagination) {
        Pageable pageable = pagination.toPageable();
        Page<ProductDocument> docs = productSearchOperations.findLatestProducts(pageable);
        return toGetProductList(docs);
    }

    /**
     * 카테고리별 상품 조회 (NoSQL).
     * includeSubcategories=true 면 하위 카테고리 전체 포함, false 면 해당 카테고리만.
     */
    public ProductResponse.CategoryProducts getCategoryProducts(Long categoryId,
                                                                boolean includeSubcategories,
                                                                PaginationDto.PaginationRequest pagination) {
        CategoryDocument category = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        List<Long> categoryIds = includeSubcategories
                ? collectSubCategoryIds(category)
                : List.of(categoryId);

        Pageable pageable = pagination.toPageable();
        Page<ProductDocument> docs = productSearchOperations.findProductsByCategory(categoryIds, pageable);

        List<ProductDto.ProductSummary> items = docs.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        return ProductResponse.CategoryProducts.builder()
                .category(toCategoryDetail(category))
                .items(items)
                .pagination(toPaginationInfo(docs))
                .build();
    }

    // -------------------------------------------------------------------------
    // Helper methods
    // -------------------------------------------------------------------------

    private ProductResponse.GetProductList toGetProductList(Page<ProductDocument> docs) {
        List<ProductDto.ProductSummary> items = docs.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
        return ProductResponse.GetProductList.builder()
                .items(items)
                .pagination(toPaginationInfo(docs))
                .build();
    }

    private PaginationDto.PaginationInfo toPaginationInfo(Page<ProductDocument> docs) {
        return PaginationDto.PaginationInfo.builder()
                .totalItems((int) docs.getTotalElements())
                .totalPages(docs.getTotalPages())
                .currentPage(docs.getNumber() + 1) // 1-based
                .perPage(docs.getNumberOfElements())
                .build();
    }

    private CategoryDto.Detail toCategoryDetail(CategoryDocument doc) {
        CategoryDto.Detail.DetailBuilder builder = CategoryDto.Detail.builder()
                .id(doc.getId())
                .name(doc.getName())
                .slug(doc.getSlug())
                .description(doc.getDescription())
                .level(doc.getLevel())
                .imageUrl(doc.getImageUrl());

        if (doc.getParent() != null) {
            builder.parent(CategoryDto.ParentCategory.builder()
                    .id(doc.getParent().getId())
                    .name(doc.getParent().getName())
                    .slug(doc.getParent().getSlug())
                    .build());
        }

        return builder.build();
    }

    /**
     * 전체 카테고리를 조회해 메모리 트리를 구성하고, root 카테고리와 그 하위(재귀) 모든 ID를 수집.
     * CategoryDocument.children 은 1단계만 임베드되므로 parent.id 기준 childrenMap 을 직접 구성.
     */
    private List<Long> collectSubCategoryIds(CategoryDocument root) {
        List<CategoryDocument> all = categoryDocumentRepository.findAll();
        Map<Long, List<CategoryDocument>> childrenMap = new HashMap<>();
        for (CategoryDocument c : all) {
            if (c.getParent() != null && c.getParent().getId() != null) {
                childrenMap.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>()).add(c);
            }
        }
        List<Long> ids = new ArrayList<>();
        collectIdsRecursive(root, childrenMap, ids);
        return ids;
    }

    private void collectIdsRecursive(CategoryDocument category,
                                     Map<Long, List<CategoryDocument>> childrenMap,
                                     List<Long> ids) {
        ids.add(category.getId());
        List<CategoryDocument> children = childrenMap.getOrDefault(category.getId(), List.of());
        for (CategoryDocument child : children) {
collectIdsRecursive(child, childrenMap, ids);
        }
    }
}
