package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * NoSQL(MongoDB) 기반 카테고리 조회 서비스
 * - getAllCategories: CategoryDocument flat 조회 후 메모리 트리 구성 (RDB CategoryQueryService와 동등 로직)
 * - getCategoryProducts: CategoryDocument.children에서 하위 카테고리 ID 수집 후 ProductDocument.categories.id in 쿼리
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Primary
@Transactional(readOnly = true)
public class NoSqlCategoryQueryService implements CategoryQueryHandler {

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final MongoTemplate mongoTemplate;
    private final ProductNoSqlMapper productNoSqlMapper;

    private static final String PRODUCTS_COLLECTION = "products";

    /**
     * 전체 카테고리 트리 조회 (NoSQL)
     * - CategoryDocument를 flat하게 조회한 후 메모리에서 트리 구성
     * - RDB CategoryQueryService.getAllCategories와 동등한 로직
     */
    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        // 전체 카테고리 flat 조회
        List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();

        // Map<부모 ID, 자식 리스트> 구성
        Map<Long, List<CategoryDocument>> childrenMap = buildChildrenMap(allCategories);

        // root 카테고리(level) 필터링
        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : 1;

        List<CategoryDocument> rootCategories = allCategories.stream()
                .filter(c -> c.getLevel() != null && c.getLevel() == targetLevel)
                .toList();

        // 트리 구조 구성
        return rootCategories.stream()
                .map(root -> buildCategoryTree(root, childrenMap))
                .toList();
    }

    /**
     * 카테고리별 상품 조회 (NoSQL)
     * - 부모 카테고리 + 하위 카테고리(includeSubCategories=true)에 속한 상품 조회
     * - ProductDocument.categories.id in 쿼리로 조회
     * - 페이징 지원
     */
    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 부모 카테고리 조회
        CategoryDocument parentCategory = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 상세 DTO 변환
        CategoryDto.Detail categoryDetail = toCategoryDetail(parentCategory);

        // 검색할 카테고리 ID 목록 수집
        List<Long> categoryIds = collectCategoryIds(parentCategory, query.isIncludeSubCategories());

        // 페이징 정보
        Pageable pageable = query.getRequest().toPageable();

        // MongoDB 쿼리: categories.id in categoryIds + DELETED 제외
        Criteria criteria = new Criteria().andOperator(
                Criteria.where("categories.id").in(categoryIds),
                Criteria.where("status").ne("DELETED")
        );

        Query searchQuery = new Query(criteria).with(pageable);

        // 전체 카운트 (페이징용)
        long totalItems = mongoTemplate.count(
                new Query(criteria).skip(0).limit(0),
                ProductDocument.class,
                PRODUCTS_COLLECTION
        );

        // 상품 조회
        List<ProductDocument> documents = mongoTemplate.find(
                searchQuery,
                ProductDocument.class,
                PRODUCTS_COLLECTION
        );

        // Page 객체 생성 (totalPages 등 자동 계산)
        Page<ProductDocument> page = new PageImpl<>(documents, pageable, totalItems);

        // DTO 변환
        List<ProductDto.ProductSummary> items = documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보 Build
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) page.getTotalElements())
                .totalPages(page.getTotalPages())
                .currentPage(page.getNumber() + 1)
                .perPage(page.getNumberOfElements())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    // ----------------------------------------- Helper Methods ----------------------------------------------

    /**
     * 전체 카테고리를 Map<부모 ID, 자식 리스트> 형태로 구성
     * - RDB CategoryQueryService.buildChildrenMap과 동등한 로직
     */
    private Map<Long, List<CategoryDocument>> buildChildrenMap(List<CategoryDocument> categories) {
        Map<Long, List<CategoryDocument>> map = new HashMap<>();
        for (CategoryDocument category : categories) {
            if (category.getParent() != null) {
                Long parentId = category.getParent().getId();
                map.computeIfAbsent(parentId, k -> new ArrayList<>()).add(category);
            }
        }
        return map;
    }

    /**
     * 재귀적으로 부모 카테고리 → 자식 카테고리 트리 구성
     * - RDB CategoryQueryService.buildCategoryTree와 동등한 로직
     */
    private CategoryDto.Category buildCategoryTree(CategoryDocument category,
                                                    Map<Long, List<CategoryDocument>> categoryMap) {
        // 1. 현재 카테고리를 DTO로 변환
        CategoryDto.Category categoryDto = toCategoryDto(category);

        // 2. 현재 카테고리의 자식 리스트
        List<CategoryDocument> children = categoryMap.getOrDefault(category.getId(), List.of());
        if (!children.isEmpty()) {
            // 자식이 있는 경우 재귀적으로 모두 DTO로 변환
            List<CategoryDto.Category> childDtos = children.stream()
                    .map(child -> buildCategoryTree(child, categoryMap))
                    .toList();
            categoryDto.setChildren(childDtos);
        }

        return categoryDto;
    }

    /**
     * 검색할 카테고리 ID 목록 수집
     * - includeSubCategories=true: 부모 + 1단계 하위 카테고리 ID (RDB collectSubCategoryIds와 동등)
     * - includeSubCategories=false: 부모 카테고리 ID만
     */
    private List<Long> collectCategoryIds(CategoryDocument parentCategory, boolean includeSubCategories) {
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(parentCategory.getId());

        if (includeSubCategories && parentCategory.getChildren() != null) {
            parentCategory.getChildren().forEach(child -> categoryIds.add(child.getId()));
        }

        return categoryIds;
    }

    /**
     * CategoryDocument → CategoryDto.Category 변환
     * - CategoryDto.Category.id는 String 타입이므로 변환 필요
     */
    private CategoryDto.Category toCategoryDto(CategoryDocument document) {
        return CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .build();
    }

    /**
     * CategoryDocument → CategoryDto.Detail 변환
     * - CategoryDto.Detail.id는 Long 타입
     */
    private CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
        CategoryDto.ParentCategory parent = null;
        if (document.getParent() != null) {
            parent = CategoryDto.ParentCategory.builder()
                    .id(document.getParent().getId())
                    .name(document.getParent().getName())
                    .slug(document.getParent().getSlug())
                    .build();
        }

        return CategoryDto.Detail.builder()
                .id(document.getId())
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .parent(parent)
                .build();
    }
}
