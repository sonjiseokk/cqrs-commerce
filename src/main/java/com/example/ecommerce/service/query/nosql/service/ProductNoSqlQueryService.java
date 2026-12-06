package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.common.SortParamUtil;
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
import java.util.Objects;
import java.util.Set;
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

    // 최신/인기 상품 조회 고정 개수
    private static final int TOP_PRODUCTS_LIMIT = 5;

    // 카테고리별 상품 조회 허용 정렬 필드 (camelCase 기준)
    private static final Set<String> CATEGORY_SORT_ALLOWED_FIELDS = Set.of("createdAt", "price", "name");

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
        // 최신 상품 상위 5개 (createdAt DESC, id DESC)
        List<ProductDocument> productDocuments = productDocumentOperations.findNewProducts(TOP_PRODUCTS_LIMIT);

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        // 인기 상품 상위 5개 (리뷰 수 DESC, 리뷰가 없으면 빈 리스트)
        List<ProductDocument> productDocuments = productDocumentOperations.findPopularProducts(TOP_PRODUCTS_LIMIT);

        return productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 카테고리별 상품 목록 조회 (NoSQL 기반)
     * <p>
     * 하위 카테고리 포함 여부에 따라 조회할 카테고리 ID를 수집하고,
     * 정렬 화이트리스트(createdAt/price/name) 검증 후 페이징 조회한다.
     */
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 조회할 카테고리 ID 수집 (하위 카테고리 포함 여부 반영)
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        if (query.isIncludeSubCategories() && categoryDocument.getChildren() != null) {
            categoryDocument.getChildren().stream()
                    .map(CategoryDocument.ChildCategory::getId)
                    .filter(Objects::nonNull)
                    .forEach(categoryIds::add);
        }

        // 정렬 화이트리스트 검증 및 Mongo 경로 매핑
        PaginationDto.PaginationRequest request = query.getRequest() != null
                ? query.getRequest()
                : PaginationDto.PaginationRequest.builder().build();
        Sort sort = resolveCategorySort(request.getSort());
        Pageable pageable = PageRequest.of(request.getPage() - 1, request.getSize(), sort);

        // 상품 페이징 조회
        Page<ProductDocument> page = productDocumentOperations.findByCategoryIds(categoryIds, pageable);

        List<ProductDto.ProductSummary> items = page.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) page.getTotalElements())
                .totalPages(page.getTotalPages())
                .currentPage(page.getNumber() + 1)
                .perPage(request.getSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(productNoSqlMapper.toCategoryDetailDto(categoryDocument))
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    /**
     * 카테고리별 상품 조회 정렬 파라미터 검증 및 MongoDB 필드 경로 매핑
     * <p>
     * 허용 필드: createdAt / price(basePrice 기준) / name
     * 허용 밖 필드는 IllegalArgumentException 발생
     */
    private Sort resolveCategorySort(String sortParam) {
        String[] parts = sortParam.split(":");
        String field = SortParamUtil.convertToCamelCase(parts[0]);

        if (!CATEGORY_SORT_ALLOWED_FIELDS.contains(field)) {
            throw new IllegalArgumentException("정렬 불가 필드: " + field);
        }

        Sort.Direction direction = parts.length > 1 && parts[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        // price는 basePrice 기준으로 정렬
        String mongoPath = "price".equals(field) ? "price.basePrice" : field;

        return Sort.by(direction, mongoPath);
    }
}
