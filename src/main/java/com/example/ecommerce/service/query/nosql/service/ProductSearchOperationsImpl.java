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
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductSearchOperationsImpl implements ProductSearchOperations {

    private static final String PRODUCT_COLLECTION = "products";

    /**
     * 카테고리 상품 조회 API의 sort 필드 → Mongo 문서 경로 매핑 (allowlist)
     * SortParamUtil은 snake→camel만 변환하므로 price/rating은 중첩 필드로 해석되지 않는 함정을 회피한다.
     * 미등록 필드는 기본 정렬(createdAt desc)로 폴백한다.
     */
    private static final Map<String, String> SORT_PROPERTY_MAPPING = Map.of(
            "createdAt", "createdAt",
            "name", "name",
            "price", "price.basePrice",
            "rating", "rating.average"
    );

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
    public List<ProductDocument> findNewProducts(int limit) {
        Query query = new Query(Criteria.where("status").ne("DELETED"))
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")))
                .limit(limit);

        log.debug("MongoDB findNewProducts query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, PRODUCT_COLLECTION);
    }

    @Override
    public List<ProductDocument> findPopularProducts(int limit) {
        Query query = new Query(new Criteria().andOperator(
                        Criteria.where("status").ne("DELETED"),
                        Criteria.where("rating.count").exists(true).gt(0)))
                .with(Sort.by(Sort.Order.desc("rating.count"), Sort.Order.desc("id")))
                .limit(limit);

        log.debug("MongoDB findPopularProducts query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, PRODUCT_COLLECTION);
    }

    @Override
    public Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable) {
        Criteria criteria = new Criteria().andOperator(
                Criteria.where("status").ne("DELETED"),
                Criteria.where("categories.id").in(categoryIds)
        );

        long totalItems = mongoTemplate.count(new Query(criteria), ProductDocument.class, PRODUCT_COLLECTION);

        Query query = new Query(criteria)
                .with(toMongoSort(pageable.getSort()))
                .skip((long) pageable.getPageNumber() * pageable.getPageSize())
                .limit(pageable.getPageSize());

        log.debug("MongoDB findProductsByCategoryIds query: {}", query);

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, PRODUCT_COLLECTION);

        return new PageImpl<>(content, pageable, totalItems);
    }

    /**
     * Pageable의 sort를 Mongo 문서 경로 기반 Sort로 변환한다.
     * allowlist에 없는 필드가 있으면 기본 정렬(createdAt desc)로 폴백한다.
     */
    private Sort toMongoSort(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return Sort.by(Sort.Order.desc("createdAt"));
        }

        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            String mappedProperty = SORT_PROPERTY_MAPPING.get(order.getProperty());
            if (mappedProperty == null) {
                return Sort.by(Sort.Order.desc("createdAt"));
            }
            orders.add(new Sort.Order(order.getDirection(), mappedProperty));
        }

        return Sort.by(orders);
    }
}

