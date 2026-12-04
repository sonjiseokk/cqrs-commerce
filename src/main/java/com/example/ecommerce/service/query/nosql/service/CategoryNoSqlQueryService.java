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
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Primary
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        List<CategoryDocument> categories = categoryDocumentRepository.findAll();
        Map<Long, List<CategoryDocument>> childrenByParent = buildChildrenByParent(categories);
        int targetLevel = query != null && query.getLevel() != null ? query.getLevel() : 1;

        return categories.stream()
                .filter(category -> targetLevel == category.getLevel())
                .map(category -> toCategoryTree(category, childrenByParent))
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        CategoryDocument category = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        Set<Long> categoryIds = new LinkedHashSet<>();
        categoryIds.add(category.getId());
        if (query.isIncludeSubCategories()) {
            collectDescendantIds(category.getId(), buildChildrenByParent(categoryDocumentRepository.findAll()), categoryIds);
        }

        Page<ProductDocument> products = productSearchOperations.findProductsByCategoryIds(
                List.copyOf(categoryIds), query.getRequest().toPageable());
        List<ProductDto.ProductSummary> items = products.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo pagination = PaginationDto.PaginationInfo.builder()
                .totalItems((int) products.getTotalElements())
                .totalPages(products.getTotalPages())
                .currentPage(products.getNumber() + 1)
                .perPage(products.getSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(toCategoryDetail(category))
                .items(items)
                .pagination(pagination)
                .build();
    }

    private Map<Long, List<CategoryDocument>> buildChildrenByParent(List<CategoryDocument> categories) {
        Map<Long, List<CategoryDocument>> childrenByParent = new HashMap<>();
        for (CategoryDocument category : categories) {
            if (category.getParent() != null) {
                childrenByParent.computeIfAbsent(category.getParent().getId(), ignored -> new ArrayList<>())
                        .add(category);
            }
        }
        return childrenByParent;
    }

    private void collectDescendantIds(Long parentId,
                                      Map<Long, List<CategoryDocument>> childrenByParent,
                                      Set<Long> categoryIds) {
        for (CategoryDocument child : childrenByParent.getOrDefault(parentId, List.of())) {
            if (categoryIds.add(child.getId())) {
                collectDescendantIds(child.getId(), childrenByParent, categoryIds);
            }
        }
    }

    private CategoryDto.Category toCategoryTree(CategoryDocument category,
                                                Map<Long, List<CategoryDocument>> childrenByParent) {
        return CategoryDto.Category.builder()
                .id(String.valueOf(category.getId()))
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl())
                .children(childrenByParent.getOrDefault(category.getId(), List.of()).stream()
                        .map(child -> toCategoryTree(child, childrenByParent))
                        .toList())
                .build();
    }

    private CategoryDto.Detail toCategoryDetail(CategoryDocument category) {
        CategoryDto.Detail.DetailBuilder builder = CategoryDto.Detail.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl());

        if (category.getParent() != null) {
            builder.parent(CategoryDto.ParentCategory.builder()
                    .id(category.getParent().getId())
                    .name(category.getParent().getName())
                    .slug(category.getParent().getSlug())
                    .build());
        }
        return builder.build();
    }
}
