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
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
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
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Primary
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductDocumentOperations productDocumentOperations;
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
        // 최상위 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 최상위 카테고리 정보 DTO 변환
        // category에 사용
        CategoryDto.Detail categoryDetail = toCategoryDetail(categoryDocument);

        // 서브 카테고리를 포함시키는 경우
        if (query.isIncludeSubCategories()) {
            // 부모 + 자식 카테고리의 모든 카테고리 ID 조회 (재귀 수집)
            List<Long> collectedIds = collectSubCategoryIds(categoryDocument);

            // 카테고리 ID에 속하는 모든 Product 조회
            Pageable pageable = query.getRequest().toPageable();
            Page<ProductDocument> result = productDocumentOperations.findByCategoryIds(collectedIds, pageable);

            // DTO 변환
            List<ProductDto.ProductSummary> items = result.getContent().stream()
                    .map(productNoSqlMapper::toProductSummaryDto)
                    .toList();

            // 페이징 정보 Build
            PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                    .totalItems((int) result.getTotalElements())
                    .totalPages(result.getTotalPages())
                    .currentPage(result.getNumber() + 1)
                    .perPage(result.getSize())
                    .build();

            return ProductResponse.CategoryProducts.builder()
                    .category(categoryDetail)
                    .items(items)
                    .pagination(paginationInfo)
                    .build();
        }
        return null;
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
    private CategoryDto.Category buildCategoryTree(CategoryDocument category, Map<Long, List<CategoryDocument>> childrenMap) {
        // 1. 현재 카테고리를 DTO로 변환
        CategoryDto.Category categoryDto = CategoryDto.Category.builder()
                .id(String.valueOf(category.getId()))
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl())
                .build();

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

    /**
     * 부모 카테고리 ID + 모든 하위 카테고리 ID를 재귀적으로 수집한다.
     * CategoryDocument.children 은 직계 자식만 유지하므로,
     * 자식 CategoryDocument 를 추가 조회하여 재귀 탐색한다.
     */
    private List<Long> collectSubCategoryIds(CategoryDocument parentCategory) {
        List<Long> ids = new ArrayList<>();
        // 부모 카테고리 ID 추가
        ids.add(parentCategory.getId());

        // 직계 자식 카테고리에 대해 재귀 수집
        if (parentCategory.getChildren() != null) {
            for (CategoryDocument.ChildCategory child : parentCategory.getChildren()) {
                if (child == null || child.getId() == null) {
                    continue;
                }
                categoryDocumentRepository.findById(child.getId())
                        .ifPresent(childDocument -> ids.addAll(collectSubCategoryIds(childDocument)));
            }
        }

        return ids;
    }

    // CategoryDocument -> CategoryDto.Detail 변환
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
