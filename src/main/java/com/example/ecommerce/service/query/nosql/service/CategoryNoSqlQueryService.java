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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Primary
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

        // root 카테고리(level) 필터링
        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : 1; // 기본값: 최상위

        List<CategoryDocument> rootCategories = allCategories.stream()
                .filter(c -> c.getLevel() != null && c.getLevel() == targetLevel)
                .toList();

        // 트리 구조 구성
        return rootCategories.stream()
                .map(this::buildCategoryTree)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 최상위 카테고리 존재 확인
        CategoryDocument parentCategory = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 최상위 카테고리 정보 DTO 변환
        // category에 사용
        CategoryDto.Detail categoryDetail = toCategoryDetail(parentCategory);

        // 서브 카테고리를 포함시키는 경우
        if (query.isIncludeSubCategories()) {
            // 부모 + 자식 카테고리의 모든 카테고리 ID 조회
            List<Long> collectedIds = collectSubCategoryIds(parentCategory);

            // 카테고리 ID에 속하는 모든 Product 조회
            Page<ProductDocument> result = productSearchOperations.searchProductsByCategoryIds(
                    collectedIds, query.getRequest().toPageable());

            // DTO 변환
            List<ProductDto.ProductSummary> items = result.getContent().stream()
                    .map(productNoSqlMapper::toProductSummaryDto)
                    .toList();

            // 페이징 정보 Build
            PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                    .totalItems((int) result.getTotalElements())
                    .totalPages(result.getTotalPages())
                    .currentPage(result.getNumber())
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

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument category) {
        // 1. 현재 카테고리를 DTO로 변환
        CategoryDto.Category categoryDto = toCategoryDto(category);

        // 2. 현재 카테고리의 자식 리스트
        List<CategoryDocument> children = categoryDocumentRepository.findByParentId(category.getId());
        if (!children.isEmpty()) {
            // 자식이 있는 경우 재귀적으로 모두 DTO로 변환
            List<CategoryDto.Category> childDto = children.stream()
                    .map(this::buildCategoryTree)
                    .toList();
            categoryDto.setChildren(childDto);
        }

        return categoryDto;
    }

    // 부모 + 직계 자식(1레벨) 카테고리 ID 수집 (RDB collectSubCategoryIds 와 동일 계약)
    private List<Long> collectSubCategoryIds(CategoryDocument parentCategory) {
        List<Long> ids = new ArrayList<>();

        // 자식 카테고리 조회 (임베디드 children)
        if (parentCategory.getChildren() != null) {
            parentCategory.getChildren().forEach(child -> ids.add(child.getId()));
        }

        // 부모 카테고리 추가
        ids.add(parentCategory.getId());

        return ids;
    }

    // CategoryDocument -> CategoryDto.Category 변환 (id 는 String 으로 변환)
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
