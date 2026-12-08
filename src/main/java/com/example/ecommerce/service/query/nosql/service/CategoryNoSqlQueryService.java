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
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * MongoDB 기반 카테고리 조회 서비스
 * (CategoryQueryHandler 의 RDB CategoryQueryService 와 대칭되는 NoSQL 구현체)
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Primary
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final MongoTemplate mongoTemplate;

    /**
     * 모든 카테고리를 조회하는 API 메소드
     * - CategoryDocument 전체 flat 조회 후 parent.id 기준 childrenMap 구성
     * - level 필터(기본 1) 루트부터 재귀 트리 구성 (visited 가드로 순환 방지)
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
                .filter(doc -> Objects.equals(doc.getLevel(), targetLevel))
                .toList();

        // 트리 구조 구성 (visited 가드 공유)
        Set<Long> visited = new HashSet<>();
        return rootCategories.stream()
                .map(root -> buildCategoryTree(root, childrenMap, visited))
                .toList();
    }

    /**
     * 특정 카테고리에 속한 상품 목록 조회 (RDB getCategoriesProducts parity)
     * - status 필터 없음 (RDB parity)
     * - includeSubCategories=false 이면 자기 자신만 조회
     *   (RDB 의 null 반환 결함을 회피하여 정상 응답)
     */
    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 정보 DTO 변환
        CategoryDto.Detail categoryDetail = toCategoryDetail(categoryDocument);

        // 조회 대상 카테고리 ID 목록 결정
        List<Long> categoryIds = query.isIncludeSubCategories()
                ? collectSubCategoryIds(query.getCategoryId())
                : List.of(categoryDocument.getId());

        // 페이징/정렬 기준 (RDB parity: query.getRequest().toPageable())
        Pageable pageable = query.getRequest().toPageable();

        // 상품 조회 (카테고리 ID in 목록 필터, 정렬 적용, skip/limit)
        Query mongoQuery = new Query(Criteria.where("categories.id").in(categoryIds))
                .with(toMongoSort(pageable))
                .skip(pageable.getOffset())
                .limit(pageable.getPageSize());
        List<ProductDocument> productDocuments = mongoTemplate.find(mongoQuery, ProductDocument.class);

        // 총 개수 (count 쿼리)
        long totalItems = mongoTemplate.count(
                new Query(Criteria.where("categories.id").in(categoryIds)),
                ProductDocument.class);

        // 상품 요약 DTO 매핑
        List<ProductDto.ProductSummary> items = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보 Build (currentPage 는 1-based — 계획 결정)
        int perPage = pageable.getPageSize();
        int totalPages = perPage > 0 ? (int) Math.ceil((double) totalItems / perPage) : 0;
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(pageable.getPageNumber() + 1)
                .perPage(perPage)
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 전체 카테고리를 Map<부모 ID, 자식 리스트> 형태로 구성 (parent 가 null 인 문서는 키에서 제외)
    private Map<Long, List<CategoryDocument>> buildChildrenMap(List<CategoryDocument> categories) {
        Map<Long, List<CategoryDocument>> map = new HashMap<>();
        for (CategoryDocument category : categories) {
            if (category.getParent() != null && category.getParent().getId() != null) {
                map.computeIfAbsent(category.getParent().getId(), k -> new ArrayList<>()).add(category);
            }
        }
        return map;
    }

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 구성 (visited 가드로 순환 참조 방지)
    private CategoryDto.Category buildCategoryTree(CategoryDocument category,
                                                   Map<Long, List<CategoryDocument>> childrenMap,
                                                   Set<Long> visited) {
        // 이미 방문한 노드(순환 데이터)는 자식을 확장하지 않는다
        if (category.getId() != null && !visited.add(category.getId())) {
            return toCategoryDto(category, new ArrayList<>());
        }

        List<CategoryDocument> children = category.getId() == null
                ? List.of()
                : childrenMap.getOrDefault(category.getId(), List.of());

        List<CategoryDto.Category> childDtos = new ArrayList<>();
        for (CategoryDocument child : children) {
            childDtos.add(buildCategoryTree(child, childrenMap, visited));
        }

        return toCategoryDto(category, childDtos);
    }

    // CategoryDocument -> CategoryDto.Category 수동 매핑 (id 는 String.valueOf 변환)
    private CategoryDto.Category toCategoryDto(CategoryDocument category, List<CategoryDto.Category> children) {
        return CategoryDto.Category.builder()
                .id(category.getId() != null ? String.valueOf(category.getId()) : null)
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl())
                .children(children)
                .build();
    }

    // CategoryDocument -> CategoryDto.Detail 수동 매핑 (id 는 Long 그대로)
    private CategoryDto.Detail toCategoryDetail(CategoryDocument category) {
        CategoryDto.Detail detail = CategoryDto.Detail.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl())
                .build();

        if (category.getParent() != null) {
            detail.setParent(CategoryDto.ParentCategory.builder()
                    .id(category.getParent().getId())
                    .name(category.getParent().getName())
                    .slug(category.getParent().getSlug())
                    .build());
        }

        return detail;
    }

    // 루트 카테고리에서 시작해 전체 하위 트리 ID 수집 (스택 순회 + visited 가드)
    private List<Long> collectSubCategoryIds(Long rootCategoryId) {
        Map<Long, List<CategoryDocument>> childrenMap = buildChildrenMap(categoryDocumentRepository.findAll());

        List<Long> collectedIds = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(rootCategoryId);

        while (!stack.isEmpty()) {
            Long currentId = stack.pop();
            if (currentId == null || !visited.add(currentId)) {
                continue;
            }
            collectedIds.add(currentId);
            for (CategoryDocument child : childrenMap.getOrDefault(currentId, List.of())) {
                stack.push(child.getId());
            }
        }

        return collectedIds;
    }

    // Pageable 의 Sort 를 Mongo Sort 로 매핑 (페이지 간 순서 안정성을 위해 _id tie-break 보강)
    private Sort toMongoSort(Pageable pageable) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            orders.add(new Sort.Order(order.getDirection(), order.getProperty()));
        }

        boolean hasIdOrder = false;
        for (Sort.Order order : orders) {
            if ("_id".equals(order.getProperty())) {
                hasIdOrder = true;
                break;
            }
        }
        if (!hasIdOrder) {
            orders.add(Sort.Order.asc("_id"));
        }

        return Sort.by(orders.toArray(new Sort.Order[0]));
    }
}