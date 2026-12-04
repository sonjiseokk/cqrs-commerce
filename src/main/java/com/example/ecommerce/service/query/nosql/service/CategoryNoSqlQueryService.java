package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Qualifier("noSqlCategoryQuery")
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductNoSqlQueryService productNoSqlQueryService;

    /**
     * 전체 카테고리를 트리 구조로 조회 (NoSql)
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

    /**
     * 카테고리별 상품 조회 (NoSql) - ProductNoSqlQueryService에 위임
     */
    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        ProductQuery.ProductsByCategory productsQuery = ProductQuery.ProductsByCategory.builder()
                .categoryId(query.getCategoryId())
                .includeSubCategories(query.isIncludeSubCategories())
                .pagination(query.getRequest())
                .build();

        return productNoSqlQueryService.getProductsByCategory(productsQuery);
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 전체 카테고리를 Map 형태로 구성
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

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument category, Map<Long, List<CategoryDocument>> categoryMap) {
        // 1. 현재 카테고리를 DTO로 변환
        CategoryDto.Category categoryDto = toCategoryDto(category);

        // 2. 현재 카테고리의 자식 리스트
        List<CategoryDocument> child = categoryMap.getOrDefault(category.getId(), new ArrayList<>());
        if (!child.isEmpty()) {
            // 자식이 있는 경우 재귀적으로 모두 DTO로 변환
            List<CategoryDto.Category> childDto = child.stream()
                    .map(childCategory -> buildCategoryTree(childCategory, categoryMap))
                    .toList();
            categoryDto.setChildren(childDto);
        }

        return categoryDto;
    }

    // CategoryDocument -> CategoryDto.Category 변환
    private CategoryDto.Category toCategoryDto(CategoryDocument doc) {
        return CategoryDto.Category.builder()
                .id(doc.getId() != null ? String.valueOf(doc.getId()) : null)
                .name(doc.getName())
                .slug(doc.getSlug())
                .description(doc.getDescription())
                .level(doc.getLevel())
                .imageUrl(doc.getImageUrl())
                .build();
    }
}