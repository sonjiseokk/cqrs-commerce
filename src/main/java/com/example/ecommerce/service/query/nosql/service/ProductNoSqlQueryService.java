package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.BrandDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.SellerDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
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

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductNoSqlQueryService implements ProductQueryHandler {
    private static final int DEFAULT_LIMIT = 10;

    private final ProductDocumentOperations productDocumentOperations;
    private final SellerDocumentRepository sellerDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final BrandDocumentRepository brandDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final ProductDocumentRepository productDocumentRepository;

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
        return getNewProducts(DEFAULT_LIMIT);
    }

    public List<ProductDto.ProductSummary> getNewProducts(int limit) {
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<ProductDocument> products = productDocumentRepository.findByOrderByCreatedAtDesc(pageable);
        
        return products.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        return getPopularProducts(DEFAULT_LIMIT);
    }

    public List<ProductDto.ProductSummary> getPopularProducts(int limit) {
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
        
        // 인기 점수 계산: viewCount * 1 + salesCount * 10 + rating.average * 100
        List<ProductDocument> allProducts = productDocumentRepository.findAll(pageable).getContent();
        
        return allProducts.stream()
                .map(product -> {
                    long viewScore = product.getViewCount() != null ? product.getViewCount() : 0L;
                    long salesScore = product.getSalesCount() != null ? product.getSalesCount() * 10L : 0L;
                    double ratingScore = product.getRating() != null && product.getRating().getAverage() != null 
                            ? product.getRating().getAverage() * 100L 
                            : 0L;
                    
                    long popularityScore = viewScore + salesScore + (long) ratingScore;
                    return new ProductWithScore(product, popularityScore);
                })
                .sorted(Comparator.comparingLong(ProductWithScore::getPopularityScore).reversed())
                .limit(limit)
                .map(ProductWithScore::getProduct)
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());
    }

    // 인기 점수 계산용 내부 클래스
    private static class ProductWithScore {
        private final ProductDocument product;
        private final long popularityScore;

        public ProductWithScore(ProductDocument product, long popularityScore) {
            this.product = product;
            this.popularityScore = popularityScore;
        }

        public ProductDocument getProduct() {
            return product;
        }

        public long getPopularityScore() {
            return popularityScore;
        }
    }

    @Override
    public List<ProductDto.ProductSummary> getProductsByCategory(Long categoryId, int limit) {
        if (categoryId == null) {
            return List.of();
        }

        Pageable pageable = PageRequest.of(0, limit);
        List<ProductDocument> products = productDocumentRepository.findByCategoriesId(categoryId, pageable);

        return products.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .collect(Collectors.toList());
    }
}
