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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Primary
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final MongoTemplate mongoTemplate;

    /**
     * 모든 카테고리를 조회하는 API 메소드
     * @param query
     * @return
     */
    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        // root 카테고리(level) 필터링
        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : 1; // 기본값: 최상위

        List<CategoryDocument> rootCategories = categoryDocumentRepository.findByLevel(targetLevel);

        // 트리 구조 구성 (children 임베디드 문서 기반)
        return rootCategories.stream()
                .map(this::buildCategoryTree)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        // 카테고리 존재 확인
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(query.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("category", query.getCategoryId()));

        // 카테고리 정보 DTO 변환 (category에 사용)
        CategoryDto.Detail categoryDetail = toCategoryDetail(categoryDocument);

        // 조회 대상 카테고리 ID 수집
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryDocument.getId());
        if (query.isIncludeSubCategories() && categoryDocument.getChildren() != null) {
            categoryDocument.getChildren().forEach(child -> categoryIds.add(child.getId()));
        }

        // 페이징/정렬 구성 (Mongo 프로퍼티명으로 변환)
        PaginationDto.PaginationRequest request = query.getRequest() != null
                ? query.getRequest()
                : PaginationDto.PaginationRequest.builder().build();

        Sort mongoSort = buildMongoSort(request.getSort());
        Pageable pageable = PageRequest.of(request.getPage() - 1, request.getSize());

        Query mongoQuery = new Query(
                new Criteria().andOperator(
                        Criteria.where("categories.id").in(categoryIds),
                        Criteria.where("status").ne("DELETED")
                )
        ).with(mongoSort)
                .skip(pageable.getOffset())
                .limit(pageable.getPageSize());

        // count는 skip/limit 제거 후 수행
        long totalItems = mongoTemplate.count(mongoQuery.skip(0).limit(0), ProductDocument.class, "products");

        List<ProductDocument> content = mongoTemplate.find(mongoQuery, ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = content.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        int totalPages = (int) Math.ceil((double) totalItems / request.getSize());

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(request.getPage())
                .perPage(request.getSize())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    //-----------------------------------------Helper Method----------------------------------------------

    // 재귀적으로 카테고리 Document -> DTO 트리 구성
    private CategoryDto.Category buildCategoryTree(CategoryDocument document) {
        CategoryDto.Category categoryDto = CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .build();

        if (document.getChildren() != null && !document.getChildren().isEmpty()) {
            List<CategoryDto.Category> childDtos = document.getChildren().stream()
                    .map(child -> {
                        CategoryDto.Category childDto = CategoryDto.Category.builder()
                                .id(String.valueOf(child.getId()))
                                .name(child.getName())
                                .slug(child.getSlug())
                                .level(child.getLevel())
                                .build();
                        return childDto;
                    })
                    .toList();
            categoryDto.setChildren(childDtos);
        }

        return categoryDto;
    }

    // CategoryDocument -> CategoryDto.Detail 수동 매핑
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

    /**
     * "created_at:desc" 형태의 sort 문자열을 Mongo 프로퍼티명 기반 Sort로 변환한다.
     * snake_case -> camelCase 매핑 (rating_count -> rating.count 등 특수 케이스 포함)
     */
    private Sort buildMongoSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        }

        List<Sort.Order> orders = new ArrayList<>();
        String[] parts = sortParam.split(",");
        for (String part : parts) {
            String[] tokens = part.trim().split(":");
            String field = tokens[0].trim();
            String direction = tokens.length > 1 ? tokens[1].trim().toLowerCase() : "asc";

            String mongoField = toMongoProperty(field);
            if ("desc".equals(direction)) {
                orders.add(Sort.Order.desc(mongoField));
            } else {
                orders.add(Sort.Order.asc(mongoField));
            }
        }
        // 안정적인 정렬을 위해 id 보조 정렬 추가
        orders.add(Sort.Order.desc("id"));
        return Sort.by(orders);
    }

    /**
     * RDB 컬럼명(snake_case)을 Mongo 프로퍼티명으로 변환한다.
     * 예: created_at -> createdAt, rating_count -> rating.count, base_price -> price.basePrice
     */
    private String toMongoProperty(String field) {
        return switch (field) {
            case "created_at" -> "createdAt";
            case "updated_at" -> "updatedAt";
            case "rating_count" -> "rating.count";
            case "rating_average" -> "rating.average";
            case "base_price" -> "price.basePrice";
            case "sale_price" -> "price.salePrice";
            case "discount_percentage" -> "price.discountPercentage";
            case "name" -> "name";
            case "id" -> "id";
            default -> toCamelCase(field);
        };
    }

    // snake_case -> camelCase 일반 변환
    private String toCamelCase(String field) {
        String[] segments = field.split("_");
        StringBuilder sb = new StringBuilder(segments[0]);
        for (int i = 1; i < segments.length; i++) {
            if (!segments[i].isEmpty()) {
                sb.append(Character.toUpperCase(segments[i].charAt(0)))
                        .append(segments[i].substring(1));
            }
        }
        return sb.toString();
    }
}
