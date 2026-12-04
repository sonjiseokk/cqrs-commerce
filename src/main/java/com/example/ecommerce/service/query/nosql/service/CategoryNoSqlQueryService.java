package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.repository.CategoryRepository;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.CategoryMapper;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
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
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final MongoTemplate mongoTemplate;

    @Override
    public List<com.example.ecommerce.service.dto.CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        throw new UnsupportedOperationException("NoSQL 카테고리 목록 조회는 지원하지 않습니다. RDB 구현을 사용하세요.");
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 카테고리 존재 확인 (RDB 기준)
        Category parentCategory = categoryRepository.findByIdWithParent(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 정보 DTO 변환
        com.example.ecommerce.service.dto.CategoryDto.Detail categoryDetail = categoryMapper.toCategoryDetail(parentCategory);

        // 매칭할 카테고리 ID 목록 수집
        List<Long> categoryIds = new ArrayList<>();
        if (query.isIncludeSubCategories()) {
            // 전체 카테고리 flat 조회 후 하위 카테고리 ID 수집 (RDB 로직 재사용)
            List<Category> allCategories = categoryRepository.findAll();
            Map<Long, List<Category>> childrenMap = buildChildrenMap(allCategories);
            categoryIds = collectSubCategoryIds(parentCategory, childrenMap);
        } else {
            categoryIds.add(parentCategory.getId());
        }

        // 페이징 구성 (기본: createdAt desc)
        Pageable pageable = PageRequest.of(
                Math.max(query.getRequest().getPage() - 1, 0),
                query.getRequest().getSize(),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")));

        Query mongoQuery = new Query(
                Criteria.where("status").is("ACTIVE")
                        .and("categories.id").in(categoryIds))
                .with(pageable);

        List<ProductDocument> productDocuments = mongoTemplate.find(mongoQuery, ProductDocument.class, "products");
        long totalItems = mongoTemplate.count(
                Query.query(Criteria.where("status").is("ACTIVE")
                        .and("categories.id").in(categoryIds)),
                ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages((int) Math.ceil((double) totalItems / query.getRequest().getSize()))
                .currentPage(query.getRequest().getPage())
                .perPage(items.size())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 전체 카테고리를 Map 형태로 구성 (RDB CategoryQueryService 로직 재사용)
    private Map<Long, List<Category>> buildChildrenMap(List<Category> categories) {
        Map<Long, List<Category>> map = new HashMap<>();
        for (Category category : categories) {
            if (category.getParent() != null) {
                Long parentId = category.getParent().getId();
                map.computeIfAbsent(parentId, k -> new ArrayList<>()).add(category);
            }
        }
        return map;
    }

    // 재귀적으로 부모 + 모든 하위 카테고리 ID 수집 (RDB 로직 재사용)
    private List<Long> collectSubCategoryIds(Category parentCategory, Map<Long, List<Category>> childrenMap) {
        List<Long> collectedIds = new ArrayList<>();
        collectedIds.add(parentCategory.getId());

        List<Category> childrenList = childrenMap.getOrDefault(parentCategory.getId(), new ArrayList<>());
        for (Category child : childrenList) {
            collectedIds.addAll(collectSubCategoryIds(child, childrenMap));
        }

        return collectedIds;
    }
}
