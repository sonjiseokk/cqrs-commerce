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
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Qualifier("noSqlProductQueryHandler")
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

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts(int limit) {
        int clampedLimit = Math.min(limit, 50);
        List<ProductDocument> documents = productSearchOperations.findPopularProducts(clampedLimit);
        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductDto.ProductSummary> getLatestProducts(int limit) {
        int clampedLimit = Math.min(limit, 50);
        List<ProductDocument> documents = productSearchOperations.findLatestProducts(clampedLimit);
        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());
    }

    @Override
    public ProductDto.CategoryProductsResult getCategoryProducts(ProductQuery.GetCategoryProducts query) {
        // 1. 카테고리 조회
        CategoryDocument category = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", query.getCategoryId()));

        // 2. 카테고리 ID 수집 (하위 카테고리 포함 여부)
        Set<Long> categoryIds = new LinkedHashSet<>();
        categoryIds.add(category.getId());
        if (query.isIncludeSubCategories()) {
            collectSubCategoryIds(category.getId(), categoryIds, 0);
        }

        // 3. 상품 조회
        Pageable pageable = query.getPagination().toPageable();
        Page<ProductDocument> page = productSearchOperations.findCategoryProducts(new ArrayList<>(categoryIds), pageable);

        // 4. ProductSummary 매핑
        List<ProductDto.ProductSummary> items = page.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());

        // 5. CategoryDto.Detail 빌드
        CategoryDto.Detail categoryDetail = CategoryDto.Detail.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl())
                .description(category.getDescription())
                .build();

        // 6. PaginationInfo 빌드
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) page.getTotalElements())
                .totalPages(page.getTotalPages())
                .currentPage(page.getNumber() + 1)
                .perPage(page.getNumberOfElements())
                .build();

        // 7. 결과 반환
        return ProductDto.CategoryProductsResult.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    private void collectSubCategoryIds(Long parentId, Set<Long> visited, int depth) {
        if (depth >= 10) {
            log.warn("Category recursion depth limit reached at parentId={}", parentId);
            return;
        }
        List<CategoryDocument> children = categoryDocumentRepository.findByParentId(parentId);
        for (CategoryDocument child : children) {
            if (visited.add(child.getId())) {
                collectSubCategoryIds(child.getId(), visited, depth + 1);
            }
        }
    }
}
