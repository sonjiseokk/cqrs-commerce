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
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
    private final MongoTemplate mongoTemplate;

    private static final String PRODUCTS_COLLECTION = "products";
    private static final int DEFAULT_TOP_LIMIT = 5;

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
        return getNewProducts(DEFAULT_TOP_LIMIT);
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        return getPopularProducts(DEFAULT_TOP_LIMIT);
    }

    /**
     * 최신 상품 조회 (NoSQL)
     * createdAt desc 정렬로 상위 limit 개를 조회한다. status=ACTIVE 상품만 노출.
     */
    public List<ProductDto.ProductSummary> getNewProducts(int limit) {
        Query query = new Query();
        query.addCriteria(Criteria.where("status").is("ACTIVE"));
        query.with(Sort.by(Sort.Direction.DESC, "createdAt"));
        query.limit(limit);

        List<ProductDocument> documents = mongoTemplate.find(query, ProductDocument.class, PRODUCTS_COLLECTION);

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 인기 상품 조회 (NoSQL)
     * rating.count(리뷰 수) desc 정렬로 상위 limit 개를 조회한다. status=ACTIVE 상품만 노출.
     * rating이 null/0인 상품은 DESC 정렬에서 자연스럽게 하위로 배치된다.
     */
    public List<ProductDto.ProductSummary> getPopularProducts(int limit) {
        Query query = new Query();
        query.addCriteria(Criteria.where("status").is("ACTIVE"));
        query.with(Sort.by(Sort.Direction.DESC, "rating.count"));
        query.limit(limit);

        List<ProductDocument> documents = mongoTemplate.find(query, ProductDocument.class, PRODUCTS_COLLECTION);

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 카테고리별 상품 조회 (NoSQL)
     * 특정 카테고리(및 옵션에 따라 직속 서브카테고리)에 속한 상품을 페이징 조회한다.
     * 서브카테고리 ID는 CategoryDocument의 embedded children 리스트에서 해상한다.
     */
    public ProductResponse.CategoryProducts getProductsByCategory(Long categoryId,
                                                                   boolean includeSubCategories,
                                                                   PaginationDto.PaginationRequest paginationRequest) {
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 카테고리 ID 수집 (부모 + 직속 자식)
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        if (includeSubCategories && categoryDocument.getChildren() != null) {
            categoryDocument.getChildren().stream()
                    .map(CategoryDocument.ChildCategory::getId)
                    .filter(Objects::nonNull)
                    .forEach(categoryIds::add);
        }

        // 조회 조건 구성
        Criteria finalCriteria = new Criteria().andOperator(
                Criteria.where("status").is("ACTIVE"),
                Criteria.where("categories._id").in(categoryIds)
        );

        Pageable pageable = paginationRequest.toPageable();

        // 카운트 쿼리 (페이징 미적용)
        long totalItems = mongoTemplate.count(new Query(finalCriteria), ProductDocument.class, PRODUCTS_COLLECTION);

        // 조회 쿼리 (페이징 적용)
        List<ProductDocument> documents = mongoTemplate.find(
                new Query(finalCriteria).with(pageable),
                ProductDocument.class,
                PRODUCTS_COLLECTION
        );

        List<ProductDto.ProductSummary> items = documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        int pageSize = pageable.getPageSize();
        int totalPages = pageSize > 0 ? (int) Math.ceil((double) totalItems / pageSize) : 0;

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(pageable.getPageNumber() + 1)
                .perPage(pageSize)
                .build();

        CategoryDto.Detail categoryDetail = toCategoryDetailDto(categoryDocument);

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    private CategoryDto.Detail toCategoryDetailDto(CategoryDocument categoryDocument) {
        CategoryDto.ParentCategory parentCategory = null;
        if (categoryDocument.getParent() != null) {
            parentCategory = CategoryDto.ParentCategory.builder()
                    .id(categoryDocument.getParent().getId())
                    .name(categoryDocument.getParent().getName())
                    .slug(categoryDocument.getParent().getSlug())
                    .build();
        }

        return CategoryDto.Detail.builder()
                .id(categoryDocument.getId())
                .name(categoryDocument.getName())
                .slug(categoryDocument.getSlug())
                .description(categoryDocument.getDescription())
                .level(categoryDocument.getLevel())
                .imageUrl(categoryDocument.getImageUrl())
                .parent(parentCategory)
                .build();
    }
}
