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
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    private final MongoTemplate mongoTemplate;
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();

        Map<Long, List<CategoryDocument>> childrenMap = buildChildrenMap(allCategories);

        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : 1;

        List<CategoryDocument> rootCategories = allCategories.stream()
                .filter(c -> c.getLevel() != null && c.getLevel() == targetLevel)
                .toList();

        return rootCategories.stream()
                .map(root -> buildCategoryTree(root, childrenMap))
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        CategoryDocument parentCategory = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        CategoryDto.Detail categoryDetail = toCategoryDetailDto(parentCategory);

        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);

        if (query.isIncludeSubCategories()) {
            List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();
            List<Long> subCategoryIds = collectSubCategoryIds(categoryId, allCategories);
            categoryIds.addAll(subCategoryIds);
        }

        Pageable pageable = query.getRequest().toPageable();

        Criteria categoryCriteria = Criteria.where("categories.id").in(categoryIds);
        Criteria statusCriteria = Criteria.where("status").is("ACTIVE");
        Criteria finalCriteria = new Criteria().andOperator(categoryCriteria, statusCriteria);

        Query queryObj = new Query(finalCriteria).with(pageable);

        long totalItems = mongoTemplate.count(queryObj.skip(0).limit(0), ProductDocument.class, "products");

        List<ProductDocument> documents = mongoTemplate.find(queryObj, ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages((int) Math.ceil((double) totalItems / pageable.getPageSize()))
                .currentPage(pageable.getPageNumber() + 1)
                .perPage(pageable.getPageSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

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

    private CategoryDto.Category buildCategoryTree(CategoryDocument category, Map<Long, List<CategoryDocument>> categoryMap) {
        CategoryDto.Category categoryDto = toCategoryDto(category);

        List<CategoryDocument> children = categoryMap.getOrDefault(category.getId(), new ArrayList<>());
        if (!children.isEmpty()) {
            List<CategoryDto.Category> childDtos = children.stream()
                    .map(child -> buildCategoryTree(child, categoryMap))
                    .toList();
            categoryDto.setChildren(childDtos);
        }

        return categoryDto;
    }

    private List<Long> collectSubCategoryIds(Long parentId, List<CategoryDocument> allCategories) {
        List<Long> result = new ArrayList<>();

        List<CategoryDocument> children = allCategories.stream()
                .filter(c -> c.getParent() != null && c.getParent().getId().equals(parentId))
                .toList();

        for (CategoryDocument child : children) {
            result.add(child.getId());
            result.addAll(collectSubCategoryIds(child.getId(), allCategories));
        }

        return result;
    }

    private CategoryDto.Category toCategoryDto(CategoryDocument document) {
        CategoryDto.Category categoryDto = CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .build();

        if (document.getChildren() != null && !document.getChildren().isEmpty()) {
            List<CategoryDto.Category> children = document.getChildren().stream()
                    .map(child -> CategoryDto.Category.builder()
                            .id(String.valueOf(child.getId()))
                            .name(child.getName())
                            .slug(child.getSlug())
                            .level(child.getLevel())
                            .build())
                    .collect(Collectors.toList());
            categoryDto.setChildren(children);
        }

        return categoryDto;
    }

    private CategoryDto.Detail toCategoryDetailDto(CategoryDocument document) {
        CategoryDto.Detail.CategoryDtoDetailBuilder builder = CategoryDto.Detail.builder()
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
