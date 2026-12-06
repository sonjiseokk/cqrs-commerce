package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductSearchOperationsImpl implements ProductSearchOperations {

    private static final String PRODUCTS_COLLECTION = "products";
    private static final String DELETED_STATUS = "DELETED";
    private static final int NEW_PRODUCTS_LIMIT = 5;
    private static final int POPULAR_PRODUCTS_LIMIT = 5;

    /**
     * 정렬 허용 필드 화이트리스트 (MongoDB 문서 실제 경로)
     */
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "updatedAt", "name", "price.basePrice", "rating.average", "rating.count"
    );
    private static final String DEFAULT_SORT_FIELD = "createdAt";
    private static final Sort.Direction DEFAULT_SORT_DIRECTION = Sort.Direction.DESC;

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts command) {
        Pageable pageable = command.getPagination().toPageable();

        List<Criteria> criteriaList = new ArrayList<>();

        if (command.getStatus() != null) {
            criteriaList.add(Criteria.where("status").is(command.getStatus().toUpperCase()));
        }

        if (command.getMinPrice() != null) {
            criteriaList.add(Criteria.where("basePrice").gte(command.getMinPrice()));
        }

        if (command.getMaxPrice() != null) {
            criteriaList.add(Criteria.where("basePrice").lte(command.getMaxPrice()));
        }

        if (command.getCategory() != null && !command.getCategory().isEmpty()) {
            criteriaList.add(Criteria.where("categoryIds").in(command.getCategory()));
        }

        if (command.getSeller() != null) {
            criteriaList.add(Criteria.where("sellerId").is(command.getSeller()));
        }

        if (command.getBrand() != null) {
            criteriaList.add(Criteria.where("brandId").is(command.getBrand()));
        }

        if (command.getInStock() != null) {
            criteriaList.add(Criteria.where("inStock").is(command.getInStock()));
        }

        if (command.getSearch() != null && !command.getSearch().isEmpty()) {
            Criteria searchCriteria = new Criteria().orOperator(
                    Criteria.where("name").regex(command.getSearch(), "i"),
                    Criteria.where("shortDescription").regex(command.getSearch(), "i"),
                    Criteria.where("fullDescription").regex(command.getSearch(), "i"),
                    Criteria.where("materials").regex(command.getSearch(), "i")
            );
            criteriaList.add(searchCriteria);
        }

        if (command.getCreatedFrom() != null) {
            criteriaList.add(Criteria.where("createdAt").gte(command.getCreatedFrom()));
        }

        if (command.getCreatedTo() != null) {
            criteriaList.add(Criteria.where("createdAt").lte(command.getCreatedTo()));
        }

        Criteria finalCriteria = new Criteria();
        if (!criteriaList.isEmpty()) {
            finalCriteria.andOperator(criteriaList.toArray(new Criteria[0]));
        }

        Query query = new Query(finalCriteria).with(pageable);

        log.debug("MongoDB query: {}", query);

        long totalItems = mongoTemplate.count(query.skip(0).limit(0), ProductDocument.class, "products");

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        return new PageImpl<>(content, pageable, totalItems);
    }

    @Override
    public List<ProductDocument> findNewProducts() {
        Query query = new Query(Criteria.where("status").ne(DELETED_STATUS))
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")))
                .limit(NEW_PRODUCTS_LIMIT);

        log.debug("MongoDB findNewProducts query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, PRODUCTS_COLLECTION);
    }

    @Override
    public List<ProductDocument> findPopularProducts() {
        Criteria criteria = new Criteria().andOperator(
                Criteria.where("status").ne(DELETED_STATUS),
                Criteria.where("rating.count").gt(0)
        );

        Query query = new Query(criteria)
                .with(Sort.by(Sort.Order.desc("rating.count"), Sort.Order.desc("id")))
                .limit(POPULAR_PRODUCTS_LIMIT);

        log.debug("MongoDB findPopularProducts query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, PRODUCTS_COLLECTION);
    }

    @Override
    public Page<ProductDocument> findCategoryProducts(List<Long> categoryIds, Pageable pageable) {
        Criteria criteria = new Criteria().andOperator(
                Criteria.where("categories.id").in(categoryIds),
                Criteria.where("status").ne(DELETED_STATUS)
        );

        long totalItems = mongoTemplate.count(new Query(criteria).skip(0).limit(0),
                ProductDocument.class, PRODUCTS_COLLECTION);

        int page = pageable.getPageNumber();
        int size = pageable.getPageSize();

        Query query = new Query(criteria)
                .with(resolveAllowedSort(pageable))
                .skip((long) page * size)
                .limit(size);

        log.debug("MongoDB findCategoryProducts query: {}", query);

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, PRODUCTS_COLLECTION);

        return new PageImpl<>(content, pageable, totalItems);
    }

    /**
     * Pageable의 정렬을 화이트리스트 필드로 검증해 MongoDB Sort로 변환한다.
     * 허용되지 않은 필드(또는 미지정)는 createdAt desc로 폴백하고, id desc를 tie-breaker로 추가한다.
     */
    private Sort resolveAllowedSort(Pageable pageable) {
        if (pageable.getSort().isSorted()) {
            for (org.springframework.data.domain.Sort.Order order : pageable.getSort()) {
                String field = order.getProperty();
                if (ALLOWED_SORT_FIELDS.contains(field)) {
                    Sort.Direction direction = order.isAscending() ? Sort.Direction.ASC : Sort.Direction.DESC;
                    return Sort.by(new Sort.Order(direction, field), Sort.Order.desc("id"));
                }
            }
        }

        return Sort.by(Sort.Order.desc(DEFAULT_SORT_FIELD), Sort.Order.desc("id"));
    }
}

