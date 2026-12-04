package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * NoSQL(MongoDB) 기반 카테고리 상품 조회 서비스.
 * <p>
 * {@link com.example.ecommerce.service.query.CategoryQueryHandler}를 구현하지 않는 독립 서비스로,
 * 기존 RDB 핸들러(getAllCategories)에는 영향을 주지 않는다.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService {

    private static final String DEFAULT_SORT_FIELD = "createdAt";
    private static final Sort.Direction DEFAULT_SORT_DIRECTION = Sort.Direction.DESC;

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductDocumentOperations productDocumentOperations;
    private final ProductNoSqlMapper productNoSqlMapper;

    /**
     * 카테고리 상품 목록 조회 (NoSQL)
     * <p>
     * includeSubCategories=true 인 경우 부모 + 직자식 1단계 카테고리 ID로 조회한다.
     *
     * @param query 카테고리 상품 조회 조건
     * @return 카테고리 상세 + 상품 목록 + 페이징 정보
     */
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 1. 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 2. 카테고리 상세 DTO 변환
        CategoryDto.Detail categoryDetail = productNoSqlMapper.toCategoryDetailDto(categoryDocument);

        // 3. 카테고리 ID 수집 (includeSubCategories 시 부모 + 직자식 1단계)
        List<Long> categoryIds = collectCategoryIds(categoryId, query.isIncludeSubCategories());

        // 4. 정렬 allowlist 적용 (Mongo 필드명 매핑)
        Pageable pageable = toMongoPageable(query.getRequest().toPageable());

        // 5. NoSQL에서 카테고리 상품 조회
        Page<ProductDocument> productPage = productDocumentOperations.findCategoryProducts(categoryIds, pageable);

        // 6. DTO 매핑 + 페이징 정보 구성
        List<ProductDto.ProductSummary> items = productPage.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        long totalItems = productPage.getTotalElements();
        int totalPages = productPage.getTotalPages();
        int currentPage = productPage.getNumber() + 1;
        int perPage = productPage.getNumberOfElements();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(currentPage)
                .perPage(perPage)
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    // 부모 + 직자식(1단계) 카테고리 ID 수집
    private List<Long> collectCategoryIds(Long categoryId, boolean includeSubCategories) {
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);

        if (includeSubCategories) {
            categoryDocumentRepository.findByParentId(categoryId).stream()
                    .map(CategoryDocument::getId)
                    .forEach(categoryIds::add);
        }

        return categoryIds;
    }

    /**
     * 정렬 allowlist: RDB toOrderSpecifiers 허용 필드(createdAt/price/name)와 일치.
     * Mongo는 존재하지 않는 필드 sort를 조용히 무시하는 특성 때문에,
     * 허용 목록 외 필드는 기본값(createdAt desc)으로 폴백한다.
     */
    private Pageable toMongoPageable(Pageable pageable) {
        Sort sort = pageable.getSort();
        if (!sort.isSorted()) {
            return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                    Sort.by(DEFAULT_SORT_DIRECTION, DEFAULT_SORT_FIELD));
        }

        Sort.Order order = sort.iterator().next();
        String mongoField;
        Sort.Direction direction;
        switch (order.getProperty()) {
            case "createdAt" -> {
                mongoField = "createdAt";
                direction = order.getDirection();
            }
            case "price" -> {
                mongoField = "price.basePrice";
                direction = order.getDirection();
            }
            case "name" -> {
                mongoField = "name";
                direction = order.getDirection();
            }
            default -> {
                mongoField = DEFAULT_SORT_FIELD;
                direction = DEFAULT_SORT_DIRECTION;
                log.warn("카테고리 상품 조회 정렬 불가 필드: {} → 기본값(createdAt desc)으로 폴백", order.getProperty());
            }
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(direction, mongoField));
    }
}