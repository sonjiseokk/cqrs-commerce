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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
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

/**
 * MongoDB(CDC 연동 읽기 저장소) 기반 카테고리 조회 서비스.
 * <p>
 * RDB 구현체({@code com.example.ecommerce.service.query.rdb.CategoryQueryService}) 대신
 * {@link Primary}로 주입되어 {@code CategoryQueryHandler} 호출을 가로챈다.
 * 시맨틱 기준은 RDB 구현과 parity를 유지한다.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Primary
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final MongoTemplate mongoTemplate;
    private final ProductNoSqlMapper productNoSqlMapper;

    /**
     * 모든 카테고리를 트리 구조로 조회하는 API 메소드
     *
     * @param query level 필터 (기본값: 1 = 최상위)
     * @return 루트 카테고리 기준 트리 구조
     */
    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        // 전체 카테고리 문서 flat 조회
        List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();

        // Map<부모 ID, 자식 리스트> 구성 (parent.id 기준)
        Map<Long, List<CategoryDocument>> childrenMap = buildChildrenMap(allCategories);

        // root 카테고리(level) 필터링 — RDB getAllCategories와 동일한 동작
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
     * 카테고리별 상품 조회 API 메소드.
     * <p>
     * RDB 구현과의 차이: {@code includeSubCategories=false}인 경우에도 해당 카테고리의
     * 상품을 정상 반환한다 (RDB는 null을 반환하는 미완성 상태).
     *
     * @param query 카테고리 ID, 서브카테고리 포함 여부, 페이징 요청
     * @return 카테고리 정보 + 상품 페이지
     */
    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 카테고리 존재 확인
        CategoryDocument category = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 정보 DTO 변환
        CategoryDto.Detail categoryDetail = toCategoryDetail(category);

        // 대상 카테고리 ID 결정: 자기 자신 (+ 서브 카테고리 포함 시 직계 1단계 자식)
        // — RDB collectSubCategoryIds와 parity (전체 서브트리 확장 금지)
        List<Long> targetIds = new ArrayList<>();
        targetIds.add(category.getId());
        if (query.isIncludeSubCategories()) {
            categoryDocumentRepository.findByParentId(category.getId()).stream()
                    .map(CategoryDocument::getId)
                    .forEach(targetIds::add);
        }

        // 대상 카테고리에 속하는 상품 조회 (정렬/페이징은 요청 파라미터 그대로 사용)
        Pageable pageable = resolvePageable(query.getRequest());
        Query mongoQuery = new Query(Criteria.where("categories.id").in(targetIds)).with(pageable);

        long totalItems = mongoTemplate.count(mongoQuery.skip(0).limit(0), ProductDocument.class, "products");
        List<ProductDocument> documents = mongoTemplate.find(mongoQuery, ProductDocument.class, "products");
        Page<ProductDocument> result = new PageImpl<>(documents, pageable, totalItems);

        // ProductDocument -> ProductSummary 매핑
        List<ProductDto.ProductSummary> items = result.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보 Build (currentPage는 1-based — NoSQL 상품 조회 측 관례)
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) result.getTotalElements())
                .totalPages(result.getTotalPages())
                .currentPage(result.getNumber() + 1)
                .perPage(result.getSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 전체 카테고리를 Map<부모 ID, 자식 리스트> 형태로 구성
    private Map<Long, List<CategoryDocument>> buildChildrenMap(List<CategoryDocument> categories) {
        Map<Long, List<CategoryDocument>> map = new HashMap<>();
        for (CategoryDocument category : categories) {
            if (category.getParent() != null && category.getParent().getId() != null) {
                map.computeIfAbsent(category.getParent().getId(), k -> new ArrayList<>()).add(category);
            }
        }
        return map;
    }

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 트리 구조로 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument document, Map<Long, List<CategoryDocument>> childrenMap) {
        // 1. 현재 카테고리를 DTO로 변환 (CategoryDto.Category.id는 String 타입)
        CategoryDto.Category categoryDto = CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .build();

        // 2. 현재 카테고리의 자식 리스트
        List<CategoryDocument> children = childrenMap.getOrDefault(document.getId(), List.of());
        if (!children.isEmpty()) {
            // 자식이 있는 경우 재귀적으로 모두 DTO로 변환
            List<CategoryDto.Category> childDtos = children.stream()
                    .map(child -> buildCategoryTree(child, childrenMap))
                    .toList();
            categoryDto.setChildren(childDtos);
        }

        return categoryDto;
    }

    // CategoryDocument -> CategoryDto.Detail 변환
    private CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
        CategoryDto.Detail detail = CategoryDto.Detail.builder()
                .id(document.getId())
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .build();

        if (document.getParent() != null) {
            detail.setParent(CategoryDto.ParentCategory.builder()
                    .id(document.getParent().getId())
                    .name(document.getParent().getName())
                    .slug(document.getParent().getSlug())
                    .build());
        }

        return detail;
    }

    // 페이징 요청 정규화 후 Pageable 생성
    // (@ModelAttribute 바인딩 시 @Builder.Default 미적용 환경 대비 기본값 보정)
    private Pageable resolvePageable(PaginationDto.PaginationRequest request) {
        if (request == null) {
            return PaginationDto.PaginationRequest.builder().build().toPageable();
        }

        int page = request.getPage() > 0 ? request.getPage() : 1;
        int size = request.getSize() > 0 ? request.getSize() : 10;
        String sort = (request.getSort() != null && !request.getSort().isBlank())
                ? request.getSort()
                : "created_at:desc";

        return PaginationDto.PaginationRequest.builder()
                .page(page)
                .size(size)
                .sort(sort)
                .build()
                .toPageable();
    }
}