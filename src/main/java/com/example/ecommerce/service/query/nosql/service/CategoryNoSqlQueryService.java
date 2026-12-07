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
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 카테고리 조회의 NoSQL(MongoDB) 구현체.
 * <p>
 * app.query.source=nosql 설정 시 활성화되며, RDB 구현체(CategoryQueryService)와
 * 동일한 응답 형태를 반환한다.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@ConditionalOnProperty(name = "app.query.source", havingValue = "nosql")
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final MongoTemplate mongoTemplate;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : 1; // 기본값: 최상위

        List<CategoryDocument> rootCategories = categoryDocumentRepository.findByLevel(targetLevel);

        return rootCategories.stream()
                .map(this::buildCategoryTree)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        CategoryDocument category = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 대상 카테고리 ID 수집 (자기 자신 + 하위 카테고리)
        List<Long> collectedIds = new ArrayList<>();
        collectedIds.add(category.getId());
        if (query.isIncludeSubCategories()) {
            for (CategoryDocument.ChildCategory child : category.getChildren()) {
                collectedIds.add(child.getId());
            }
        }

        // 페이징 구성 (기본 정렬: createdAt desc)
        PaginationDto.PaginationRequest paginationRequest = query.getRequest() != null
                ? query.getRequest()
                : PaginationDto.PaginationRequest.builder().build();
        Pageable pageable = PageRequest.of(
                paginationRequest.getPage() - 1,
                paginationRequest.getSize(),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );

        Query mongoQuery = new Query(Criteria.where("categories.id").in(collectedIds))
                .with(pageable);

        log.debug("MongoDB category products query: {}", mongoQuery);

        long totalItems = mongoTemplate.count(
                new Query(Criteria.where("categories.id").in(collectedIds)),
                ProductDocument.class, "products");

        List<ProductDocument> content = mongoTemplate.find(mongoQuery, ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = content.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages((int) Math.ceil((double) totalItems / pageable.getPageSize()))
                .currentPage(paginationRequest.getPage())
                .perPage(items.size())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(toCategoryDetail(category))
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // CategoryDocument -> CategoryDto.Category 변환 후 children 재귀 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument document) {
        CategoryDto.Category dto = toCategoryDto(document);

        List<CategoryDocument> children = categoryDocumentRepository.findByParentId(document.getId());
        if (!children.isEmpty()) {
            dto.setChildren(children.stream()
                    .map(this::buildCategoryTree)
                    .toList());
        }

        return dto;
    }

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