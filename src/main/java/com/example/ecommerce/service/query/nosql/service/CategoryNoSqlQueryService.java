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
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final MongoTemplate mongoTemplate;
    private final ProductNoSqlMapper productNoSqlMapper;

    /**
     * 카테고리 목록 조회 (트리 구조)
     * RDB CategoryQueryService.getAllCategories 미러링
     *
     * @param query
     * @return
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
     * 카테고리별 상품 목록 조회
     * RDB CategoryQueryService.getCategoryProducts + ProductQueryRepository.getCategoriesProducts 미러링
     */
    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 최상위 카테고리 존재 확인 (CategoryDocument는 parent를 내장하므로 findById로 충분)
        CategoryDocument parentCategory = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 최상위 카테고리 정보 DTO 변환
        // category에 사용
        CategoryDto.Detail categoryDetail = toCategoryDetail(parentCategory);

        // 서브 카테고리를 포함시키는 경우
        if (query.isIncludeSubCategories()) {
            // 부모 + 직계 자식 카테고리의 모든 카테고리 ID 조회
            // (CategoryDocument.children은 직계 자식만 내장)
            List<Long> collectedIds = collectSubCategoryIds(parentCategory);

            // Pageable 변환
            Pageable pageable = query.getRequest().toPageable();

            // 정렬 기준 변환 (RDB toOrderSpecifiers 미러링)
            Sort mongoSort = toMongoSort(pageable.getSort());

            // 카테고리 ID에 속하는 모든 Product 조회
            Criteria criteria = Criteria.where("categories.id").in(collectedIds);

            Query findQuery = new Query(criteria)
                    .with(mongoSort)
                    .skip(pageable.getOffset())
                    .limit(pageable.getPageSize());
            List<ProductDocument> productDocuments = mongoTemplate.find(findQuery, ProductDocument.class, "products");

            // 카운트 쿼리 (RDB countDistinct 미러링: criteria만 적용)
            long total = mongoTemplate.count(new Query(criteria), ProductDocument.class, "products");

            List<ProductDto.ProductSummary> items = productDocuments.stream()
                    .map(productNoSqlMapper::toProductSummaryDto)
                    .toList();

            // 페이징 정보 Build (RDB PageImpl의 getTotalElements/getTotalPages/getNumber/getSize 미러링)
            PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                    .totalItems((int) total)
                    .totalPages((int) Math.ceil((double) total / pageable.getPageSize()))
                    .currentPage(pageable.getPageNumber())
                    .perPage(pageable.getPageSize())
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

    // 전체 카테고리를 Map 형태로 구성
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

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument category, Map<Long, List<CategoryDocument>> childrenMap) {
        // 1. 현재 카테고리를 DTO로 변환
        CategoryDto.Category categoryDto = toCategoryDto(category);

        // 2. 현재 카테고리의 자식 리스트
        List<CategoryDocument> children = childrenMap.getOrDefault(category.getId(), new ArrayList<>());
        if (!children.isEmpty()) {
            // 자식이 있는 경우 재귀적으로 모두 DTO로 변환
            List<CategoryDto.Category> childDto = children.stream()
                    .map(childCategory -> buildCategoryTree(childCategory, childrenMap))
                    .toList();
            categoryDto.setChildren(childDto);
        }

        return categoryDto;
    }

    // 부모 + 직계 자식 카테고리 ID 수집 (RDB collectSubCategoryIds 미러링: 직계만, 재귀 아님)
    private List<Long> collectSubCategoryIds(CategoryDocument parentCategory) {
        List<Long> ids = new ArrayList<>();
        // 부모 카테고리 추가
        ids.add(parentCategory.getId());

        // 직계 자식 카테고리 추가
        if (parentCategory.getChildren() != null) {
            for (CategoryDocument.ChildCategory child : parentCategory.getChildren()) {
                ids.add(child.getId());
            }
        }
        return ids;
    }

    // 정렬 기준 변환 (RDB ProductQueryRepository.toOrderSpecifiers 미러링)
    private Sort toMongoSort(Sort sort) {
        List<Sort.Order> orders = new ArrayList<>();

        for (Sort.Order order : sort) {
            Sort.Direction direction = order.isAscending() ? Sort.Direction.ASC : Sort.Direction.DESC;

            switch (order.getProperty()) {
                case "createdAt" -> orders.add(new Sort.Order(direction, "createdAt"));
                case "price" -> orders.add(new Sort.Order(direction, "price.basePrice"));
                case "name" -> orders.add(new Sort.Order(direction, "name"));
                default -> throw new IllegalArgumentException("정렬 불가 필드: " + order.getProperty());
            }
        }

        return Sort.by(orders);
    }

    // CategoryDocument -> CategoryDto.Category 변환 (CategoryDto.Category.id는 String)
    private CategoryDto.Category toCategoryDto(CategoryDocument category) {
        return CategoryDto.Category.builder()
                .id(String.valueOf(category.getId()))
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl())
                .build();
    }

    // CategoryDocument -> CategoryDto.Detail 변환 (CategoryMapper.toCategoryDetail 미러링)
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
