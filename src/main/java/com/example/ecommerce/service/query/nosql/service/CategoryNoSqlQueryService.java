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

/**
 * MongoDB 기반 카테고리 조회 서비스.
 * <p>
 * {@code CategoryQueryHandler}의 두 메서드를 모두 구현하며, RDB {@code CategoryQueryService}와 함께
 * 빈이 존재한다. NoSQL 읽기 전면 전환에 따라 이 구현이 {@link Primary}로 지정된다.
 * (CategoryQueryHandler 구현이 2개이므로 @Primary 누락 시 기동 실패 — 반드시 유지할 것)
 */
@Service
@Primary
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    private static final String STATUS_DELETED = "DELETED";
    private static final int DEFAULT_LEVEL = 1;

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final MongoTemplate mongoTemplate;
    private final CategoryNoSqlMapper categoryNoSqlMapper;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        // 전체 카테고리 flat 조회
        List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();

        // Map<부모 ID, 자식 리스트> 구성 — parent.id 링크 기준.
        // 문서 내장 children[] 필드는 CDC 지연 중 stale 위험과 필드 부족으로 사용하지 않는다.
        Map<Long, List<CategoryDocument>> childrenMap = buildChildrenMap(allCategories);

        // root 카테고리(level) 필터링, 기본값: 최상위
        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : DEFAULT_LEVEL;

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
        // 카테고리 존재 확인 (RDB parity: 미발견 시 ResourceNotFoundException)
        CategoryDocument category = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 정보 DTO 변환
        CategoryDto.Detail categoryDetail = categoryNoSqlMapper.toCategoryDetail(category);

        // 대상 카테고리 ID: 자기 자신 + 직계 하위(비재귀, RDB collectSubCategoryIds와 동일 시맨틱).
        // includeSubCategories=false인 경우 자기 카테고리 상품만 반환한다
        // (RDB 구현의 null 반환 결함은 재현하지 않고 합리적 동작으로 처리).
        List<Long> targetCategoryIds = new ArrayList<>();
        targetCategoryIds.add(category.getId());

        if (query.isIncludeSubCategories()) {
            categoryDocumentRepository.findByParentId(query.getCategoryId()).stream()
                    .map(CategoryDocument::getId)
                    .forEach(targetCategoryIds::add);
        }

        // 페이징/정렬 (요청 page는 1-base, toPageable()이 page-1로 변환)
        Pageable pageable = query.getRequest().toPageable();
        Sort mongoSort = ProductSortResolver.resolve(pageable.getSort());

        // 상품 쿼리: 대상 카테고리 소속 + 소프트 삭제 제외 (RDB Product @Where parity)
        Criteria criteria = Criteria.where("categories.id").in(targetCategoryIds)
                .and("status").ne(STATUS_DELETED);

        Query countQuery = new Query(criteria);
        long totalItems = mongoTemplate.count(countQuery, ProductDocument.class, "products");

        Query findQuery = new Query(criteria)
                .with(mongoSort)
                .skip((int) pageable.getOffset())
                .limit(pageable.getPageSize());

        List<ProductDocument> productDocuments = mongoTemplate.find(findQuery, ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보: currentPage는 1-base, perPage는 요청 size (계획서에서 확립한 신규 관례)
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

    //-----------------------------------------Helper Method----------------------------------------------

    // 전체 카테고리를 Map 형태로 구성 (parent.id 링크 기준)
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
        List<CategoryDocument> children = childrenMap.getOrDefault(category.getId(), List.of());
        if (!children.isEmpty()) {
            List<CategoryDto.Category> childDtos = children.stream()
                    .map(child -> buildCategoryTree(child, childrenMap))
                    .toList();
            categoryDto.setChildren(childDtos);
        }

        return categoryDto;
    }
}