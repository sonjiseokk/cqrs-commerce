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
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MongoDB 기반 카테고리 조회 핸들러.
 * <p>
 * RDB {@code CategoryQueryService}의 의미론을 미러링한다:
 * - getAllCategories: level 필터(기본 1) + children 트리 매핑
 * - getCategoryProducts: 부모+직접자식 1단계 카테고리 ID IN 조건, 페이지네이션, 정렬 화이트리스트
 */
@Service
@Primary
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService implements CategoryQueryHandler {

    /**
     * 정렬 필드 화이트리스트 (SortParamUtil 출력 프로퍼티 -> MongoDB dot-path)
     * RDB ProductQueryRepository.toOrderSpecifiers와 동일한 허용 범위.
     */
    private static final Map<String, String> SORT_FIELD_WHITELIST = Map.of(
            "createdAt", "createdAt",
            "price", "price.basePrice",
            "name", "name"
    );

    private final MongoTemplate mongoTemplate;
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;

    @Override
    public List<CategoryDto.Category> getAllCategories(CategoryQuery.ListCategory query) {
        // root 카테고리(level) 필터링 — 기본값: 최상위 (RDB와 동일)
        int targetLevel = (query != null && query.getLevel() != null)
                ? query.getLevel()
                : 1;

        List<CategoryDocument> categories = categoryDocumentRepository.findByLevel(targetLevel);

        return categories.stream()
                .map(this::toCategoryDto)
                .toList();
    }

    @Override
    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 카테고리 존재 확인 (RDB와 동일 예외)
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 카테고리 상세 정보 DTO 변환
        CategoryDto.Detail categoryDetail = toCategoryDetail(categoryDocument);

        // 카테고리 ID 수집: 자기 자신 + 직접자식 1단계 (includeSubCategories 기준, RDB 미러링)
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        if (query.isIncludeSubCategories()) {
            categoryDocument.getChildren().stream()
                    .map(CategoryDocument.ChildCategory::getId)
                    .forEach(categoryIds::add);
        }

        // 페이징/정렬 파라미터 (1-based page)
        PaginationDto.PaginationRequest request = query.getRequest() != null
                ? query.getRequest()
                : PaginationDto.PaginationRequest.builder().build();
        int page = request.getPage();
        int size = request.getSize();
        Sort sort = toSort(request.getSort());

        Criteria criteria = Criteria.where("categories.id").in(categoryIds)
                .and("status").ne("DELETED");

        // 전체 개수
        long totalItems = mongoTemplate.count(new Query(criteria), ProductDocument.class, "products");

        // 페이지 조회
        Query pageQuery = new Query(criteria)
                .with(sort)
                .skip((long) (page - 1) * size)
                .limit(size);

        log.debug("MongoDB query (category products): {}", pageQuery);

        List<ProductDocument> documents = mongoTemplate.find(pageQuery, ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 페이징 정보 Build (currentPage는 1-based 원값 유지)
        int totalPages = (int) ((totalItems + size - 1) / size);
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

    // CategoryDocument -> CategoryDto.Detail
    private CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
        CategoryDto.ParentCategory parent = null;
        if (document.getParent() != null) {
            parent = CategoryDto.ParentCategory.builder()
                    .id(document.getParent().getId())
                    .name(document.getParent().getName())
                    .slug(document.getParent().getSlug())
                    .build();
        }

        return CategoryDto.Detail.builder()
                .id(document.getId())
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .parent(parent)
                .build();
    }

    // CategoryDocument -> CategoryDto.Category (children 포함)
    private CategoryDto.Category toCategoryDto(CategoryDocument document) {
        List<CategoryDto.Category> children = document.getChildren() == null
                ? new ArrayList<>()
                : document.getChildren().stream()
                    .map(child -> CategoryDto.Category.builder()
                            .id(String.valueOf(child.getId()))
                            .name(child.getName())
                            .slug(child.getSlug())
                            .level(child.getLevel())
                            .build())
                    .toList();

        return CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .children(children)
                .build();
    }

    // 정렬 파라미터 -> MongoDB Sort (화이트리스트 외 필드는 예외, RDB toOrderSpecifiers 미러링)
    private Sort toSort(String sortParam) {
        String[] sortParams = sortParam.split(":");
        String sortField = SortParamUtil.convertToCamelCase(sortParams[0]);
        Sort.Direction direction = sortParams.length > 1 && sortParams[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;

        String mongoPath = SORT_FIELD_WHITELIST.get(sortField);
        if (mongoPath == null) {
            throw new IllegalArgumentException("정렬 불가 필드: " + sortField);
        }

        return Sort.by(direction, mongoPath);
    }
}
