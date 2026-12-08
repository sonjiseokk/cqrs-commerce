package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.common.SortParamUtil;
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
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Sort;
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

    private final MongoTemplate mongoTemplate;
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;

    /**
     * 모든 카테고리를 조회하는 API 메소드 (NoSQL/MongoDB 구현)
     * @param query
     * @return
     */
    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        // 전체 카테고리 문서 flat 조회
        List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();

        // Map<카테고리 ID, 문서> 구성
        Map<Long, CategoryDocument> documentMap = new HashMap<>();
        for (CategoryDocument document : allCategories) {
            if (document.getId() != null) {
                documentMap.put(document.getId(), document);
            }
        }

        // 루트 카테고리: parent가 null인 문서
        List<CategoryDocument> rootDocuments = allCategories.stream()
                .filter(document -> document.getParent() == null)
                .toList();

        // 트리 구조 구성
        return rootDocuments.stream()
                .map(root -> buildCategoryTree(root, documentMap))
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 카테고리 정보 DTO 변환 (category에 사용)
        CategoryDto.Detail categoryDetail = toCategoryDetail(categoryDocument);

        PaginationDto.PaginationRequest request = query.getRequest();

        // 대상 카테고리 ID 집합 구성: 자기 자신
        List<Long> targetCategoryIds = new ArrayList<>();
        targetCategoryIds.add(categoryId);

        // 서브 카테고리를 포함시키는 경우: 직접 자식만 (비재귀 1단계 — 손자 제외)
        if (query.isIncludeSubCategories()) {
            categoryDocumentRepository.findByParentId(categoryId).stream()
                    .map(CategoryDocument::getId)
                    .filter(id -> id != null)
                    .forEach(targetCategoryIds::add);
        }

        // 상품 쿼리: 중첩 경로 categories.id
        Query mongoQuery = Query.query(Criteria.where("categories.id").in(targetCategoryIds));

        // 정렬: Spring Sort 결과를 Mongo Sort로 변환하여 적용
        mongoQuery.with(toMongoSort(request.getSort()));

        // 페이징 계산
        int page = request.getPage();
        int size = request.getSize();
        int skip = (page - 1) * size;

        long totalItems = mongoTemplate.count(mongoQuery, ProductDocument.class);
        int totalPages = size > 0 ? (int) Math.ceil((double) totalItems / size) : 0;

        // 상품 목록 조회 및 DTO 변환
        List<ProductDto.ProductSummary> items = mongoTemplate.find(
                        mongoQuery.skip(skip).limit(size), ProductDocument.class).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보 Build
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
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

    // 재귀적으로 부모 카테고리 -> 자식 카테고리를 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument document, Map<Long, CategoryDocument> documentMap) {
        CategoryDto.Category.CategoryBuilder builder = CategoryDto.Category.builder()
                .id(document.getId() != null ? String.valueOf(document.getId()) : null)
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl());

        // 직접 자식: 전체 문서 맵에서 parent.id == 노드.id인 문서들 (레벨 무관, 트리 구조 유지)
        List<CategoryDocument> children = documentMap.values().stream()
                .filter(candidate -> candidate.getParent() != null
                        && candidate.getParent().getId() != null
                        && candidate.getParent().getId().equals(document.getId()))
                .toList();

        if (!children.isEmpty()) {
            // 자식이 있는 경우 재귀적으로 모두 DTO로 변환
            builder.children(children.stream()
                    .map(child -> buildCategoryTree(child, documentMap))
                    .toList());
        }

        return builder.build();
    }

    // CategoryDocument -> CategoryDto.Detail 변환
    private CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
        CategoryDto.Detail.DetailBuilder builder = CategoryDto.Detail.builder()
                .id(document.getId())
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl());

        if (document.getParent() != null) {
            builder.parent(CategoryDto.ParentCategory.builder()
                    .id(document.getParent().getId())
                    .name(document.getParent().getName())
                    .slug(document.getParent().getSlug())
                    .build());
        }

        return builder.build();
    }

    // Spring Sort를 Mongo Sort로 변환
    private Sort toMongoSort(String sortParam) {
        org.springframework.data.domain.Sort springSort = SortParamUtil.createBasicSortBySortParams(sortParam);

        Sort mongoSort = null;
        for (org.springframework.data.domain.Sort.Order order : springSort) {
            Sort.Direction direction = order.isAscending() ? Sort.Direction.ASC : Sort.Direction.DESC;
            Sort orderSort = Sort.by(direction, order.getProperty());
            mongoSort = (mongoSort == null) ? orderSort : mongoSort.and(orderSort);
        }

        return mongoSort;
    }
}