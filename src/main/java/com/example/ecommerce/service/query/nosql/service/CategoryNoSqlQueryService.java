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
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Primary
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final ProductNoSqlMapper productNoSqlMapper;

    /**
     * 모든 카테고리를 조회하는 API 메소드
     * @param query
     * @return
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
                : 1; // 기본값: 최상위

        List<CategoryDocument> rootCategories = allCategories.stream()
                .filter(c -> c.getLevel() != null && c.getLevel() == targetLevel)
                .toList();

        // 트리 구조 구성
        return rootCategories.stream()
                .map(root -> buildCategoryTree(root, childrenMap))
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 카테고리 존재 확인
        CategoryDocument category = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 정보 DTO 변환
        CategoryDto.Detail categoryDetail = toCategoryDetail(category);

        // 조회 대상 카테고리 ID 수집
        List<Long> categoryIds;
        if (query.isIncludeSubCategories()) {
            // 전체 카테고리 flat 조회
            List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();

            // Map<부모 ID, 자식 리스트> 구성
            Map<Long, List<CategoryDocument>> childrenMap = buildChildrenMap(allCategories);

            // 부모 + 자식 카테고리의 모든 카테고리 ID 재귀 수집
            categoryIds = collectSubCategoryIds(category, childrenMap);
        } else {
            categoryIds = List.of(query.getCategoryId());
        }

        // 카테고리 ID에 속하는 모든 Product 조회 (MongoDB)
        Pageable pageable = query.getRequest().toPageable();
        Page<ProductDocument> result = productSearchOperations.findProductsByCategoryIds(categoryIds, pageable);

        // DTO 변환
        List<ProductDto.ProductSummary> items = result.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보 Build
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) result.getTotalElements())
                .totalPages(result.getTotalPages())
                .currentPage(result.getNumber() + 1)
                .perPage(result.getNumberOfElements())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 전체 카테고리를 Map 형태로 구성
    private Map<Long, List<CategoryDocument>> buildChildrenMap(List<CategoryDocument> categories) {
        Map<Long, List<CategoryDocument>> map = new HashMap<>();
        for (CategoryDocument category : categories) {
            if (category.getParent() != null && category.getParent().getId() != null) {
                Long parentId = category.getParent().getId();
                map.computeIfAbsent(parentId, k -> new ArrayList<>()).add(category);
            }
        }
        return map;
    }

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument category, Map<Long, List<CategoryDocument>> childrenMap) {
        // 1. 현재 카테고리를 DTO로 변환
        CategoryDto.Category categoryDto = toCategoryDto(category);

        // 2. 현재 카테고리의 자식 리스트
        List<CategoryDocument> children = childrenMap.getOrDefault(category.getId(), new ArrayList<>());
        if (!children.isEmpty()) {
            // 자식이 있는 경우 재귀적으로 모두 DTO로 변환
            List<CategoryDto.Category> childDtos = children.stream()
                    .map(child -> buildCategoryTree(child, childrenMap))
                    .toList();
            categoryDto.setChildren(childDtos);
        }

        return categoryDto;
    }

    // 부모 카테고리를 포함해 자식 카테고리 ID를 재귀적으로 수집
    private List<Long> collectSubCategoryIds(CategoryDocument parentCategory, Map<Long, List<CategoryDocument>> childrenMap) {
        List<Long> ids = new ArrayList<>();
        collectCategoryIds(parentCategory, childrenMap, ids);
        return ids;
    }

    private void collectCategoryIds(CategoryDocument category, Map<Long, List<CategoryDocument>> childrenMap, List<Long> ids) {
        ids.add(category.getId());

        List<CategoryDocument> children = childrenMap.getOrDefault(category.getId(), List.of());
        for (CategoryDocument child : children) {
            collectCategoryIds(child, childrenMap, ids);
        }
    }

    // CategoryDocument -> CategoryDto.Category 수동 매핑 (CategoryDto.Category.id는 String)
    private CategoryDto.Category toCategoryDto(CategoryDocument document) {
        return CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .children(new ArrayList<>())
                .build();
    }

    // CategoryDocument -> CategoryDto.Detail 수동 매핑
    private CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
        CategoryDto.Detail.DetailBuilder builder = CategoryDto.Detail.builder()
                .id(document.getId())
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl());

        if (document.getParent() != null) {
            builder.parent(CategoryDto.ParentCategory.builder()
                    .id(document.getParent().getId())
                    .name(document.getParent().getName())
                    .slug(document.getParent().getSlug())
                    .build());
        }

        return builder.build();
    }
}
