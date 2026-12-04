package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.BrandDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductByCategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductLatestDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductPopularityDocument;
import com.example.ecommerce.service.query.nosql.entity.SellerDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductByCategoryRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductLatestRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductPopularityRepository;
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
    private final ProductPopularityRepository popularityRepository;
    private final ProductLatestRepository latestRepository;
    private final ProductByCategoryRepository categoryRepository;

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
        return getNewProducts(10);
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        return getPopularProducts(10);
    }

    /**
     * 인기 Product 조회 (조회수/판매량/평점 기반)
     */
    public List<ProductDto.ProductSummary> getPopularProducts(int limit) {
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "viewCount"));
        List<ProductPopularityDocument> popularityDocs = popularityRepository.findAllByStatusNotDeleted(pageable)
                .stream()
                .limit(limit)
                .toList();

        return popularityDocs.stream()
                .map(this::mapPopularityToProductSummary)
                .filter(product -> product != null)
                .toList();
    }

    /**
     * 최신 Product 조회 (등록일 기준)
     */
    public List<ProductDto.ProductSummary> getNewProducts(int limit) {
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<ProductLatestDocument> latestDocs = latestRepository.findByStatusNotOrderByCreatedAtDesc("DELETED", pageable)
                .stream()
                .limit(limit)
                .toList();

        return latestDocs.stream()
                .map(this::mapLatestToProductSummary)
                .filter(product -> product != null)
                .toList();
    }

    /**
     * 카테고리별 Product 조회
     */
    public List<ProductDto.ProductSummary> getProductsByCategory(Long categoryId, int limit) {
        if (categoryId == null) {
            throw new IllegalArgumentException("Category ID must not be null");
        }

        List<ProductByCategoryDocument> categoryDocs = categoryRepository.findByCategoryId(categoryId);

        return categoryDocs.stream()
                .limit(limit)
                .map(this::mapCategoryToProductSummary)
                .filter(product -> product != null)
                .toList();
    }

    /**
     * 인기 Document 를 ProductSummary 로 매핑
     */
    private ProductDto.ProductSummary mapPopularityToProductSummary(ProductPopularityDocument doc) {
        if (doc == null) {
            return null;
        }

        return ProductDto.ProductSummary.builder()
                .id(doc.getId())
                .name(doc.getName())
                .slug(doc.getSlug())
                .rating(doc.getAverageRating())
                .reviewCount(doc.getReviewCount())
                .status("ACTIVE")
                .build();
    }

    /**
     * 최신 Document 를 ProductSummary 로 매핑
     */
    private ProductDto.ProductSummary mapLatestToProductSummary(ProductLatestDocument doc) {
        if (doc == null) {
            return null;
        }

        return ProductDto.ProductSummary.builder()
                .id(doc.getId())
                .name(doc.getName())
                .slug(doc.getSlug())
                .rating(doc.getAverageRating())
                .reviewCount(doc.getReviewCount())
                .status(doc.getStatus())
                .createdAt(doc.getCreatedAt())
                .build();
    }

    /**
     * 카테고리 Document 를 ProductSummary 로 매핑
     */
    private ProductDto.ProductSummary mapCategoryToProductSummary(ProductByCategoryDocument doc) {
        if (doc == null) {
            return null;
        }

        return ProductDto.ProductSummary.builder()
                .id(doc.getProductId())
                .name(doc.getProductName())
                .slug(doc.getProductSlug())
                .rating(doc.getProductRating())
                .reviewCount(doc.getProductReviewCount())
                .status(doc.getProductStatus())
                .basePrice(doc.getBasePrice() != null ? java.math.BigDecimal.valueOf(doc.getBasePrice()) : null)
                .salePrice(doc.getSalePrice() != null ? java.math.BigDecimal.valueOf(doc.getSalePrice()) : null)
                .currency(doc.getCurrency())
                .seller(ProductDto.SellerSummary.builder()
                        .id(doc.getSellerId())
                        .build())
                .brand(ProductDto.BrandSummary.builder()
                        .id(doc.getBrandId())
                        .build())
                .build();
    }
}
