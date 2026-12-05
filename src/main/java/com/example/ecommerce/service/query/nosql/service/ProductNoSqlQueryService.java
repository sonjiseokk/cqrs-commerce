package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.BrandDocument;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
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
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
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
    private final ProductDocumentRepository productDocumentRepository;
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
        // 최신 상품 5개: createdAt 내림차순 + id 내림차순 tie-break
        // (RDB ProductQueryRepository.getNewProducts 정책 미러링, status 필터 없음)
        PageRequest pageRequest = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        return productDocumentRepository.findAll(pageRequest).getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        // 인기 상품 5개: 리뷰 수(rating.count) 내림차순
        // (RDB ProductQueryRepository.getPopularProducts 정책 미러링, status 필터 없음)
        PageRequest pageRequest = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "rating.count"));

        return productDocumentRepository.findAll(pageRequest).getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    /**
     * 카테고리별 상품 조회 (RDB CategoryQueryService.getCategoryProducts의 NoSQL 구현)
     * - includeSubCategories=true: BFS로 자기 자신 + 모든 하위 카테고리 ID 수집
     * - includeSubCategories=false: 해당 카테고리 자체만 조회 (RDB와 달리 null 대신 결과 반환)
     */
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 카테고리 존재 검증
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 조회 대상 카테고리 ID 수집
        List<Long> categoryIds = query.isIncludeSubCategories()
                ? collectCategoryIdsWithSubCategories(categoryId)
                : List.of(categoryId);

        // 페이징/정렬 (RDB ProductQueryRepository.getCategoriesProducts 정책 미러링)
        Pageable pageable = toMongoPageable(query.getRequest().toPageable());

        Page<ProductDocument> productDocuments = productDocumentRepository.findByCategories_IdIn(categoryIds, pageable);

        List<ProductDto.ProductSummary> productSummaries = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) productDocuments.getTotalElements())
                .totalPages(productDocuments.getTotalPages())
                .currentPage(productDocuments.getNumber())
                .perPage(query.getRequest().getSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(productNoSqlMapper.toCategoryDetailDto(categoryDocument))
                .items(productSummaries)
                .pagination(paginationInfo)
                .build();
    }

    /**
     * 카테고리와 모든 하위 카테고리 ID를 BFS로 수집 (visited set으로 순환 참조 방지)
     */
    private List<Long> collectCategoryIdsWithSubCategories(Long categoryId) {
        List<Long> collected = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Queue<Long> queue = new LinkedList<>();

        visited.add(categoryId);
        queue.add(categoryId);

        while (!queue.isEmpty()) {
            Long currentId = queue.poll();
            collected.add(currentId);

            for (CategoryDocument child : categoryDocumentRepository.findByParentId(currentId)) {
                if (visited.add(child.getId())) {
                    queue.add(child.getId());
                }
            }
        }

        return collected;
    }

    /**
     * RDB toOrderSpecifiers 화이트리스트(createdAt/price/name)를 MongoDB 필드 경로로 변환
     */
    private Pageable toMongoPageable(Pageable pageable) {
        List<Sort.Order> mongoOrders = new ArrayList<>();

        for (Sort.Order order : pageable.getSort()) {
            String mongoProperty;
            switch (order.getProperty()) {
                case "createdAt" -> mongoProperty = "createdAt";
                case "price" -> mongoProperty = "price.basePrice";
                case "name" -> mongoProperty = "name";
                default -> throw new IllegalArgumentException("정렬 불가 필드: " + order.getProperty());
            }
            mongoOrders.add(new Sort.Order(order.getDirection(), mongoProperty));
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(mongoOrders));
    }
}
