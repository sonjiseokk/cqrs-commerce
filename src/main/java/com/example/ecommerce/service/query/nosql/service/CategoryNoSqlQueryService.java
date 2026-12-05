package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.CategoryMapper;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryNoSqlQueryService {
    private final CategoryDocumentRepository categoryDocumentRepository;
    private final ProductDocumentRepository productDocumentRepository;
    private final CategoryMapper categoryMapper;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final MongoTemplate mongoTemplate;

    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();
        boolean includeSub = query.isIncludeSubCategories();
        PaginationDto.PaginationRequest request = query.getRequest();

        // 카테고리 존재 확인
        CategoryDocument category = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 카테고리 정보 DTO 변환
        CategoryDto.Detail categoryDetail = categoryMapper.toCategoryDetail(category);

        // 자기 자신 포함
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);

        // 서브 카테고리를 포함시키는 경우 BFS로 하위 카테고리 수집
        if (includeSub) {
            Queue<CategoryDocument> queue = new LinkedList<>();
            queue.add(category);
            while (!queue.isEmpty()) {
                CategoryDocument cur = queue.poll();
                for (CategoryDocument child : categoryDocumentRepository.findByParentId(cur.getId())) {
                    if (categoryIds.add(child.getId())) {
                        queue.add(child);
                    }
                }
            }
        }

        int page = request.getPage();
        int size = request.getSize();

        // 카테고리 ID에 속하는 상품 조회 조건
        Criteria criteria = Criteria.where("categories.id").in(categoryIds);

        long totalItems = mongoTemplate.count(new Query(criteria), ProductDocument.class, "products");
        int totalPages = (int) Math.ceil((double) totalItems / size);

        Query findQuery = new Query(criteria)
                .skip((long) (page - 1) * size)
                .limit(size)
                .with(toMongoSort(request.getSort()));

        List<ProductDocument> docs = mongoTemplate.find(findQuery, ProductDocument.class, "products");

        List<ProductDto.ProductSummary> items = docs.stream()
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

    // sort 파라미터("field:direction" 쉼표 구분)를 MongoDB Sort로 변환
    private Sort toMongoSort(String sort) {
        List<Sort.Order> orders = new ArrayList<>();

        // 기본값: 최신순
        if (sort == null || sort.isBlank()) {
            orders.add(Sort.Order.desc("createdAt"));
            orders.add(Sort.Order.desc("id"));
            return Sort.by(orders);
        }

        String[] tokens = sort.split(",");
        for (String token : tokens) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split(":");
            String field = parts[0].trim();
            String direction = parts.length > 1 ? parts[1].trim().toLowerCase() : "desc";

            String mongoField;
            switch (field) {
                case "created_at":
                case "createdAt":
                    mongoField = "createdAt";
                    break;
                case "price":
                case "basePrice":
                    mongoField = "price.basePrice";
                    break;
                case "rating":
                case "averageRating":
                    mongoField = "rating.average";
                    break;
                case "name":
                    mongoField = "name";
                    break;
                case "id":
                    mongoField = "id";
                    break;
                default:
                    mongoField = field;
                    break;
            }

            if ("asc".equals(direction)) {
                orders.add(Sort.Order.asc(mongoField));
            } else {
                orders.add(Sort.Order.desc(mongoField));
            }
        }

        // tie-breaker: id 내림차순 보장
        boolean hasIdDesc = orders.stream()
                .anyMatch(order -> "id".equals(order.getProperty()) && order.isDescending());
        if (!hasIdDesc) {
            orders.add(Sort.Order.desc("id"));
        }

        return Sort.by(orders);
    }
}
