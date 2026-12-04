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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        int level = (query != null && query.getLevel() != null) ? query.getLevel() : 1;

        List<CategoryDocument> categoryDocuments = categoryDocumentRepository.findByLevel(level);

        return categoryDocuments.stream()
                .map(this::toCategoryDto)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        CategoryDocument category = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        CategoryDto.Detail categoryDetail = toCategoryDetail(category);

        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        if (query.isIncludeSubCategories() && category.getChildren() != null) {
            category.getChildren().forEach(child -> categoryIds.add(child.getId()));
        }

        Pageable pageable = query.getRequest().toPageable();
        Page<ProductDocument> page = productSearchOperations.findProductsByCategoryIds(categoryIds, pageable);

        List<ProductDto.ProductSummary> items = page.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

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

    private CategoryDto.Category toCategoryDto(CategoryDocument document) {
        List<CategoryDto.Category> children = new ArrayList<>();
        if (document.getChildren() != null) {
            children = document.getChildren().stream()
                    .map(this::toChildCategoryDto)
                    .toList();
        }

        return CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .children(children)
                .build();
    }

    private CategoryDto.Category toChildCategoryDto(CategoryDocument.ChildCategory child) {
        return CategoryDto.Category.builder()
                .id(String.valueOf(child.getId()))
                .name(child.getName())
                .slug(child.getSlug())
                .level(child.getLevel())
                .build();
    }

    private CategoryDto.Detail toCategoryDetail(CategoryDocument category) {
        var builder = CategoryDto.Detail.builder()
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