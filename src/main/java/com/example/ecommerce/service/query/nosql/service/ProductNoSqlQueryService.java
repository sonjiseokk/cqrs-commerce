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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
@Qualifier("noSqlProductQuery")
public class ProductNoSqlQueryService implements ProductQueryHandler {
    private static final int TOP_LIMIT = 10;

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
        Pageable pageable = PageRequest.of(0, TOP_LIMIT);
        List<ProductDocument> documents = productSearchOperations.findNewProducts(pageable);

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        Pageable pageable = PageRequest.of(0, TOP_LIMIT);
        List<ProductDocument> documents = productSearchOperations.findPopularProducts(pageable);

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());
    }

    /**
     * 카테고리별 상품 조회 (NoSql)
     * 부모 카테고리 + (옵션) 서브 카테고리에 속한 상품을 MongoDB에서 페이징 조회한다.
     */
    public ProductResponse.CategoryProducts getProductsByCategory(ProductQuery.ProductsByCategory query) {
        Long categoryId = query.getCategoryId();

        // 부모 카테고리 존재 확인
        CategoryDocument parentCategory = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 조회 대상 카테고리 ID 수집 (부모 + 서브)
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        if (query.isIncludeSubCategories()) {
            collectSubCategoryIds(categoryId, categoryIds);
        }

        // 페이징 요청
        Pageable pageable = (query.getPagination() != null)
                ? query.getPagination().toPageable()
                : PageRequest.of(0, 10);

        // 상품 조회
        Page<ProductDocument> productDocuments = productSearchOperations.findProductsByCategory(categoryIds, pageable);

        List<ProductDto.ProductSummary> productSummaries = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());

        // 페이징 정보
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) productDocuments.getTotalElements())
                .totalPages(productDocuments.getTotalPages())
                .currentPage(productDocuments.getNumber() + 1)
                .perPage(productDocuments.getNumberOfElements())
                .build();

        // 카테고리 상세 정보
        CategoryDto.Detail categoryDetail = toCategoryDetail(parentCategory);

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(productSummaries)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 재귀적으로 서브 카테고리 ID 수집
    private void collectSubCategoryIds(Long parentId, List<Long> accumulated) {
        List<CategoryDocument> children = categoryDocumentRepository.findByParentId(parentId);
        for (CategoryDocument child : children) {
            if (child.getId() == null || accumulated.contains(child.getId())) {
                continue;
            }
            accumulated.add(child.getId());
            collectSubCategoryIds(child.getId(), accumulated);
        }
    }

    // CategoryDocument -> CategoryDto.Detail 변환
    private CategoryDto.Detail toCategoryDetail(CategoryDocument doc) {
        CategoryDto.ParentCategory parentDto = null;
        if (doc.getParent() != null) {
            parentDto = CategoryDto.ParentCategory.builder()
                    .id(doc.getParent().getId())
                    .name(doc.getParent().getName())
                    .slug(doc.getParent().getSlug())
                    .build();
        }

        return CategoryDto.Detail.builder()
                .id(doc.getId())
                .name(doc.getName())
                .slug(doc.getSlug())
                .description(doc.getDescription())
                .level(doc.getLevel())
                .imageUrl(doc.getImageUrl())
                .parent(parentDto)
                .build();
    }
}
