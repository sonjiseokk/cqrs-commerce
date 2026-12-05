package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.CategoryNoSqlMapper;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.CategoryQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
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
@Primary
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final CategoryNoSqlMapper categoryNoSqlMapper;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final MongoTemplate mongoTemplate;

    /**
     * 모든 카테고리를 조회하는 API 메소드 (MongoDB 기반)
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
     * 카테고리별 상품 조회 (MongoDB 기반)
     * 하위 카테고리 포함 여부에 따라 categories.id in 조건으로 조회
     */
    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 카테고리 존재 확인
        CategoryDocument category = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 정보 DTO 변환
        CategoryDto.Detail categoryDetail = categoryNoSqlMapper.toCategoryDetail(category);

        // 조회 대상 카테고리 ID 수집
        List<Long> categoryIds;
        if (query.isIncludeSubCategories()) {
            // 전체 카테고리 flat 조회 후 재귀적으로 하위 카테고리 ID 수집
            List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();
            Map<Long, List<CategoryDocument>> childrenMap = buildChildrenMap(allCategories);
            categoryIds = collectSubCategoryIds(category, childrenMap);
        } else {
            categoryIds = List.of(category.getId());
        }

        // 페이징 (기본 정렬: createdAt desc)
        Pageable pageable = (query.getRequest() != null)
                ? query.getRequest().toPageable()
                : Pageable.unpaged(Sort.by(Sort.Direction.DESC, "createdAt"));

        Query mongoQuery = new Query(Criteria.where("categories.id").in(categoryIds)).with(pageable);

        long totalItems = mongoTemplate.count(mongoQuery.skip(0).limit(0), ProductDocument.class, "products");
        List<ProductDocument> documents = mongoTemplate.find(mongoQuery, ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        int size = (pageable.isPaged()) ? pageable.getPageSize() : items.size();
        int page = (pageable.isPaged()) ? pageable.getPageNumber() + 1 : 1;

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages((size > 0) ? (int) Math.ceil((double) totalItems / size) : 0)
                .currentPage(page)
                .perPage(size)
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
                map.computeIfAbsent(category.getParent().getId(), k -> new ArrayList<>()).add(category);
            }
        }
        return map;
    }

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument category, Map<Long, List<CategoryDocument>> childrenMap) {
        // 1. 현재 카테고리를 DTO로 변환
        CategoryDto.Category categoryDto = categoryNoSqlMapper.toCategoryDto(category);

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

    // 재귀적으로 부모 + 모든 하위 카테고리 ID 수집
    private List<Long> collectSubCategoryIds(CategoryDocument parent, Map<Long, List<CategoryDocument>> childrenMap) {
        List<Long> ids = new ArrayList<>();
        ids.add(parent.getId());

        List<CategoryDocument> children = childrenMap.getOrDefault(parent.getId(), new ArrayList<>());
        for (CategoryDocument child : children) {
            ids.addAll(collectSubCategoryIds(child, childrenMap));
        }

        return ids;
    }
}
