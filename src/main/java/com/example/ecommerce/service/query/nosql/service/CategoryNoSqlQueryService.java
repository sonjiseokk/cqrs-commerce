package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.common.SortParamUtil;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.CategoryNoSqlMapper;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryNoSqlQueryHandler;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryNoSqlQueryHandler {

    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final CategoryNoSqlMapper categoryNoSqlMapper;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 1. 카테고리 존재 확인 (없으면 404)
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 2. 조회 대상 카테고리 ID 수집 (includeSubcategories면 자기 포함 전체 서브트리)
        List<Long> categoryIds = query.isIncludeSubCategories()
                ? collectSubtreeCategoryIds(categoryId)
                : List.of(categoryId);

        // 3. 정렬 매핑 (RDB parity: createdAt/price/name만 허용, 그 외 IllegalArgumentException)
        Sort sort = toSort(query.getRequest().getSort());

        // 4. 상품 조회
        Pageable pageable = PageRequest.of(
                query.getRequest().getPage() - 1,
                query.getRequest().getSize(),
                sort
        );
        Page<ProductDocument> products = productSearchOperations.findProductsByCategoryIds(categoryIds, pageable);

        // 5. 응답 구성
        List<ProductDto.ProductSummary> items = products.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) products.getTotalElements())
                .totalPages(products.getTotalPages())
                .currentPage(products.getNumber() + 1)
                .perPage(products.getSize())
                .build();

        CategoryDto.Detail categoryDetail = categoryNoSqlMapper.toCategoryDetailDto(categoryDocument);

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    /**
     * rootId 포함 전체 서브트리 카테고리 ID 수집 (BFS).
     * RDB 구현은 직계 1레벨만 수집하지만, NoSQL 구현은 의도적으로 전체 하위 트리를 포함한다.
     */
    private List<Long> collectSubtreeCategoryIds(Long rootId) {
        List<CategoryDocument> allCategories = categoryDocumentRepository.findAll();

        // Map<부모 ID, 자식 리스트> 구성
        Map<Long, List<CategoryDocument>> childrenMap = new HashMap<>();
        for (CategoryDocument category : allCategories) {
            if (category.getParent() != null && category.getParent().getId() != null) {
                childrenMap.computeIfAbsent(category.getParent().getId(), k -> new ArrayList<>()).add(category);
            }
        }

        // BFS: 자기 자신 포함 전체 서브트리
        Set<Long> collected = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(rootId);
        collected.add(rootId);

        while (!queue.isEmpty()) {
            Long currentId = queue.poll();
            for (CategoryDocument child : childrenMap.getOrDefault(currentId, List.of())) {
                if (collected.add(child.getId())) {
                    queue.add(child.getId());
                }
            }
        }

        return new ArrayList<>(collected);
    }

    /**
     * sort 파라미터를 Mongo 필드 경로로 매핑 (단일 필드, RDB parity).
     * 허용 필드: created_at(→createdAt), price(→price.basePrice), name(→name)
     */
    private Sort toSort(String sortParam) {
        String[] sortParams = sortParam.split(":");
        String field = SortParamUtil.convertToCamelCase(sortParams[0]);
        Sort.Direction direction = sortParams.length > 1 && sortParams[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        return switch (field) {
            case "createdAt" -> Sort.by(direction, "createdAt");
            case "price" -> Sort.by(direction, "price.basePrice");
            case "name" -> Sort.by(direction, "name");
            default -> throw new IllegalArgumentException("정렬 불가 필드: " + field);
        };
    }
}