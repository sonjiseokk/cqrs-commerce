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
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Primary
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

        ProductDto.ProductDetail detail = productNoSqlMapper.toProductDetailDto(productDocument, sellerDocument, brandDocument);
        detail.setRelatedProducts(computeRelatedProducts(productDocument));

        return detail;
    }

    @Override
    public List<ProductDto.ProductSummary> getNewProducts() {
        // 최신 상품 조회 (RDB parity: status 필터 없음)
        // createdAt 내림차순 + _id 내림차순(tie-break), limit 5
        Query query = new Query()
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .limit(5);

        return mongoTemplate.find(query, ProductDocument.class).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        // 인기 상품 조회 (RDB parity: status 필터 없음)
        // rating.count > 0 상품 대상, rating.count 내림차순 + _id 내림차순(tie-break), limit 5
        // RDB는 최종 조회에서 순서가 소실되는 quirk가 있으나, NoSQL에서는 정렬 순서를 보존한다 (의도적 divergence)
        Query query = new Query(Criteria.where("rating.count").gt(0))
                .with(Sort.by(Sort.Order.desc("rating.count"), Sort.Order.desc("_id")))
                .limit(5);

        return mongoTemplate.find(query, ProductDocument.class).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 관련 상품 계산 (RDB getRelatedProduct parity)
     * - 첫 번째 카테고리가 없는 경우 빈 목록 반환
     * - 동일 카테고리의 다른 상품(자기 자신 제외) 중 랜덤 5개 ($sample aggregation 사용)
     * - status 필터 없음 (RDB parity: DELETED 포함 가능 — 의도적 parity)
     */
    private List<ProductDto.RelatedProduct> computeRelatedProducts(ProductDocument productDocument) {
        if (productDocument.getCategories() == null || productDocument.getCategories().isEmpty()) {
            return List.of();
        }

        Long categoryId = productDocument.getCategories().get(0).getId();

        Criteria criteria = Criteria.where("categories.id").is(categoryId)
                .and("_id").ne(productDocument.getId());

        // 랜덤 5개: $sample aggregation 우선 사용
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(criteria),
                Aggregation.sample(5)
        );

        AggregationResults<ProductDocument> results = mongoTemplate.aggregate(
                aggregation,
                mongoTemplate.getCollectionName(ProductDocument.class),
                ProductDocument.class
        );

        return results.getMappedResults().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .map(this::toRelatedProduct)
                .toList();
    }

    /**
     * ProductSummary → RelatedProduct 변환 (필드가 부분 집합이므로 수동 빌더 변환)
     */
    private ProductDto.RelatedProduct toRelatedProduct(ProductDto.ProductSummary summary) {
        if (summary == null) {
            return null;
        }

        return ProductDto.RelatedProduct.builder()
                .id(summary.getId())
                .name(summary.getName())
                .slug(summary.getSlug())
                .shortDescription(summary.getShortDescription())
                .primaryImage(summary.getPrimaryImage())
                .basePrice(summary.getBasePrice())
                .salePrice(summary.getSalePrice())
                .currency(summary.getCurrency())
                .build();
    }
}
