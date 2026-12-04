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
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CategoryNoSqlQueryService {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final ProductNoSqlMapper productNoSqlMapper;

    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        CategoryDocument category = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(category.getId());
        if (query.isIncludeSubCategories()) {
            collectDescendantIds(category.getId(), buildChildrenByParent(categoryDocumentRepository.findAll()), categoryIds);
        }

        Page<ProductDocument> products = productSearchOperations.findProductsByCategoryIds(
                categoryIds,
                query.getRequest().toPageable()
        );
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

    private void collectDescendantIds(Long categoryId,
                                      Map<Long, List<CategoryDocument>> childrenByParent,
                                      List<Long> categoryIds) {
        for (CategoryDocument child : childrenByParent.getOrDefault(categoryId, List.of())) {
            categoryIds.add(child.getId());
            collectDescendantIds(child.getId(), childrenByParent, categoryIds);
        }
    }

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
