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
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Primary
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductDocumentOperations productDocumentOperations;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        int targetLevel = (query != null && query.getLevel() != null) ? query.getLevel() : 1;

        List<CategoryDocument> rootCategories = categoryDocumentRepository.findByLevel(targetLevel);

        return rootCategories.stream()
                .map(this::buildCategoryTree)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 1. 카테고리 존재 확인
        CategoryDocument categoryDoc = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 2. 카테고리 DTO 매핑
        CategoryDto.Detail categoryDetail = CategoryDto.Detail.builder()
                .id(categoryDoc.getId())
                .name(categoryDoc.getName())
                .slug(categoryDoc.getSlug())
                .description(categoryDoc.getDescription())
                .level(categoryDoc.getLevel())
                .imageUrl(categoryDoc.getImageUrl())
                .parent(categoryDoc.getParent() != null ?
                        CategoryDto.ParentCategory.builder()
                                .id(categoryDoc.getParent().getId())
                                .name(categoryDoc.getParent().getName())
                                .slug(categoryDoc.getParent().getSlug())
                                .build() : null)
                .build();

        // 3. 하위 카테고리 ID 수집 (BFS)
        Set<Long> allCategoryIds = new LinkedHashSet<>();
        allCategoryIds.add(categoryDoc.getId());

        if (query.isIncludeSubCategories()) {
            Queue<Long> currentLevel = new LinkedList<>();
            currentLevel.add(categoryDoc.getId());
            Set<Long> visited = new HashSet<>();
            visited.add(categoryDoc.getId());

            while (!currentLevel.isEmpty()) {
                List<Long> ids = new ArrayList<>(currentLevel);
                currentLevel.clear();

                List<CategoryDocument> docs = categoryDocumentRepository.findAllById(ids);
                for (CategoryDocument doc : docs) {
                    if (doc.getChildren() != null) {
                        for (CategoryDocument.ChildCategory child : doc.getChildren()) {
                            if (visited.add(child.getId())) {
                                allCategoryIds.add(child.getId());
                                currentLevel.add(child.getId());
                            }
                        }
                    }
                }
            }
        }

        // 4. 상품 조회
        Pageable pageable = query.getRequest() != null
                ? query.getRequest().toPageable()
                : PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ProductDocument> products = productDocumentOperations.findProductsByCategoryIds(
                new ArrayList<>(allCategoryIds), pageable);

        // 5. DTO 매핑
        List<ProductDto.ProductSummary> items = products.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 6. 페이징 정보
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) products.getTotalElements())
                .totalPages(products.getTotalPages())
                .currentPage(products.getNumber() + 1)
                .perPage(products.getNumberOfElements())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    /**
     * 카테고리 문서 기반 트리 구조 재귀 구성
     */
    private CategoryDto.Category buildCategoryTree(CategoryDocument doc) {
        CategoryDto.Category dto = CategoryDto.Category.builder()
                .id(String.valueOf(doc.getId()))
                .name(doc.getName())
                .slug(doc.getSlug())
                .description(doc.getDescription())
                .level(doc.getLevel())
                .imageUrl(doc.getImageUrl())
                .build();

        List<CategoryDocument> children = categoryDocumentRepository.findByParentId(doc.getId());
        if (!children.isEmpty()) {
            List<CategoryDto.Category> childDtos = children.stream()
                    .map(this::buildCategoryTree)
                    .toList();
            dto.setChildren(childDtos);
        }

        return dto;
    }
}