package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductNoSqlQueryService implements ProductQueryHandler {

    private static final int TOP_PRODUCTS_LIMIT = 5;

    private final ProductDocumentOperations productDocumentOperations;
    private final ProductDocumentRepository productDocumentRepository;
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final SellerDocumentRepository sellerDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final BrandDocumentRepository brandDocumentRepository;
    private final ProductSearchOperations productSearchOperations;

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

    /**
     * 최신 상품 목록 조회 (NoSQL)
     * - RDB 구현(ProductQueryRepository#getNewProducts)과 동일하게
     *   createdAt 내림차순 + id 내림차순 tie-break 기준 상위 5개를 반환한다.
     */
    @Override
    public List<ProductDto.ProductSummary> getNewProducts() {
        Sort sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        Page<ProductDocument> productDocuments =
                productDocumentRepository.findAll(PageRequest.of(0, TOP_PRODUCTS_LIMIT, sort));

        return productDocuments.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 인기 상품 목록 조회 (NoSQL)
     * - RDB 구현(ProductQueryRepository#getPopularProducts)이 리뷰 수 기준 상위 5개를 조회하는 것과 동일하게
     *   CDC로 동기화된 rating.count 내림차순 상위 5개를 반환한다. (id 내림차순 tie-break로 고정 순서 보장)
     */
    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        Sort sort = Sort.by(Sort.Order.desc("rating.count"), Sort.Order.desc("id"));
        Page<ProductDocument> productDocuments =
                productDocumentRepository.findAll(PageRequest.of(0, TOP_PRODUCTS_LIMIT, sort));

        return productDocuments.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 카테고리별 상품 목록 조회 (NoSQL)
     * - RDB 구현(CategoryQueryService#getCategoryProducts)과 동일한 응답 구조(ProductResponse.CategoryProducts)를
     *   MongoDB 문서 조회로 제공한다.
     * - includeSubCategories=true 인 경우 RDB와 동일하게 부모 + 직계 자식 카테고리 범위로 조회한다.
     * - includeSubCategories=false 인 경우 RDB와 달리 null 대신 해당 카테고리 단일 범위 조회 결과를 반환한다.
     */
    public ProductResponse.CategoryProducts getProductsByCategory(CategoryQuery.CategoryProducts query) {
        // 1. 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 2. 카테고리 응답 DTO 변환
        CategoryDto.Detail categoryDetail = productNoSqlMapper.toCategoryDetailDto(categoryDocument);

        // 3. 조회 대상 카테고리 ID 수집 (부모 + 직계 자식)
        List<Long> categoryIds = collectCategoryIds(categoryDocument, query.isIncludeSubCategories());

        // 4. 카테고리에 속한 상품 페이징 조회 (RDB와 동일한 정렬 필드 매핑 적용)
        Pageable pageable = toMongoPageable(query.getRequest().toPageable());
        Page<ProductDocument> productDocuments = productDocumentRepository.findByCategoryIds(categoryIds, pageable);

        List<ProductDto.ProductSummary> items = productDocuments.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 5. 페이징 정보 구성
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) productDocuments.getTotalElements())
                .totalPages(productDocuments.getTotalPages())
                .currentPage(productDocuments.getNumber() + 1)
                .perPage(productDocuments.getNumberOfElements())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 부모 카테고리 + (옵션) 직계 자식 카테고리 ID 수집
    private List<Long> collectCategoryIds(CategoryDocument categoryDocument, boolean includeSubCategories) {
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryDocument.getId());

        if (includeSubCategories && categoryDocument.getChildren() != null) {
            categoryDocument.getChildren().forEach(child -> categoryIds.add(child.getId()));
        }

        return categoryIds;
    }

    // RDB(ProductQueryRepository#toOrderSpecifiers)와 동일한 정렬 필드만 허용하고 MongoDB 문서 경로로 변환한다.
    private Pageable toMongoPageable(Pageable pageable) {
        List<Sort.Order> mappedOrders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String field = switch (order.getProperty()) {
                case "createdAt" -> "createdAt";
                case "price" -> "price.basePrice";
                case "name" -> "name";
                default -> throw new IllegalArgumentException("정렬 불가 필드: " + order.getProperty());
            };
            mappedOrders.add(new Sort.Order(order.getDirection(), field));
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(mappedOrders));
    }
}
