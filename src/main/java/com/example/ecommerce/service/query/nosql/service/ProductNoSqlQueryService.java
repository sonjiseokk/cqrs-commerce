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
        // 최신 상품 상위 5개 조회 (createdAt 내림차순)
        return productSearchOperations.findNewProducts(5).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        // 인기 상품 상위 5개 조회 (리뷰 수 내림차순)
        return productSearchOperations.findPopularProducts(5).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 카테고리별 상품 목록 조회 (부모 + 직계 자식 카테고리 포함, 페이지네이션)
     */
    public ProductResponse.CategoryProducts getCategoryProducts(Long categoryId, boolean includeSubcategories, PaginationDto.PaginationRequest request) {
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 카테고리 상세 정보 조립
        CategoryDto.Detail.CategoryDetailBuilder detailBuilder = CategoryDto.Detail.builder()
                .id(categoryDocument.getId())
                .name(categoryDocument.getName())
                .slug(categoryDocument.getSlug())
                .description(categoryDocument.getDescription())
                .level(categoryDocument.getLevel())
                .imageUrl(categoryDocument.getImageUrl());

        if (categoryDocument.getParent() != null) {
            detailBuilder.parent(CategoryDto.ParentCategory.builder()
                    .id(categoryDocument.getParent().getId())
                    .name(categoryDocument.getParent().getName())
                    .slug(categoryDocument.getParent().getSlug())
                    .build());
        }

        CategoryDto.Detail detail = detailBuilder.build();

        // 부모 + 직계 자식 카테고리 ID 필터 구성
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        if (includeSubcategories && categoryDocument.getChildren() != null) {
            categoryDocument.getChildren().forEach(child -> categoryIds.add(child.getId()));
        }

        Page<ProductDocument> page = productSearchOperations.findProductsByCategoryIds(categoryIds, request.toPageable());

        List<ProductDto.ProductSummary> items = page.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) page.getTotalElements())
                .totalPages(page.getTotalPages())
                .currentPage(page.getNumber() + 1)
                .perPage(page.getSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(detail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }
}
