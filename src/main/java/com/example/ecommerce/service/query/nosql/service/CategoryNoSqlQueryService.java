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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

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
     * 모든 카테고리를 조회하는 API 메소드
     * CategoryDocument의 children 임베디드를 사용해 트리 구조를 구성한다.
     */
    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        // root 카테고리 레벨 결정 (기본값: 최상위 1)
        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : 1;

        List<CategoryDocument> documents = categoryDocumentRepository.findByLevel(targetLevel);

        return documents.stream()
                .map(categoryNoSqlMapper::toCategoryDto)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 1. 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 2. 조회 대상 카테고리 ID 수집 (하위 카테고리 포함 여부)
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryDocument.getId());
        if (query.isIncludeSubCategories() && categoryDocument.getChildren() != null) {
            categoryDocument.getChildren().forEach(child -> categoryIds.add(child.getId()));
        }

        // 3. 카테고리 ID에 속하는 Product 페이징 조회
        Pageable pageable = query.getRequest().toPageable();
        Criteria criteria = Criteria.where("categories.id").in(categoryIds);

        // count용 쿼리(페이징 미적용)와 find용 쿼리를 분리해 사용
        Query countQuery = new Query(criteria);
        long totalItems = mongoTemplate.count(countQuery, ProductDocument.class, "products");

        Query findQuery = new Query(criteria).with(pageable);
        List<ProductDocument> content = mongoTemplate.find(findQuery, ProductDocument.class, "products");

        Page<ProductDocument> page = new PageImpl<>(content, pageable, totalItems);

        // 4. DTO 변환
        List<ProductDto.ProductSummary> items = page.getContent().stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(page.getTotalPages())
                .currentPage(page.getNumber() + 1)
                .perPage(page.getNumberOfElements())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryNoSqlMapper.toCategoryDetail(categoryDocument))
                .items(items)
                .pagination(paginationInfo)
                .build();
    }
}

