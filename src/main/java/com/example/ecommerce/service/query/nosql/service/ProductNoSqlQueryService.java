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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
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
    private final MongoTemplate mongoTemplate;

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
        // 최신 상품 순: createdAt 내림차순, 타이브레이크 _id 내림차순 (RDB 패리티: 상태 필터 없음)
        Query query = Query.query(Criteria.empty())
                .with(Sort.by(Sort.Direction.DESC, "createdAt", "_id"))
                .limit(5);

        return mongoTemplate.find(query, ProductDocument.class).stream()
                .map(this::toProductSummaryWithDefaults)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        // 리뷰 수 상위 상품: rating.count > 0 (리뷰 없는 상품 제외), count 내림차순, 타이브레이크 _id 오름차순
        Query query = Query.query(Criteria.where("rating.count").gt(0))
                .with(Sort.by(Sort.Order.desc("rating.count"), Sort.Order.asc("_id")))
                .limit(5);

        return mongoTemplate.find(query, ProductDocument.class).stream()
                .map(this::toProductSummaryWithDefaults)
                .toList();
    }

    /**
     * ProductDocument를 ProductSummary로 매핑한 뒤 기본값 보정을 수행한다.
     * - rating 정보가 없으면 rating 0.0, reviewCount 0으로 보정
     * - primary 이미지가 없으면 displayOrder 기준 첫 이미지로 폴백
     */
    private ProductDto.ProductSummary toProductSummaryWithDefaults(ProductDocument document) {
        ProductDto.ProductSummary summary = productNoSqlMapper.toProductSummaryDto(document);
        if (summary == null) {
            return null;
        }

        if (summary.getRating() == null) {
            summary.setRating(0.0);
            summary.setReviewCount(0);
        }

        if (summary.getPrimaryImage() == null && document.getImages() != null && !document.getImages().isEmpty()) {
            Comparator<ProductDocument.Image> byDisplayOrder = Comparator.comparing(
                    ProductDocument.Image::getDisplayOrder,
                    Comparator.nullsLast(Comparator.naturalOrder()));

            document.getImages().stream()
                    .min(byDisplayOrder)
                    .ifPresent(image -> summary.setPrimaryImage(
                            ProductDto.ImageSummary.builder()
                                    .url(image.getUrl())
                                    .altText(image.getAltText())
                                    .build()));
        }

        return summary;
    }
}
