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

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductSearchOperationsImpl implements ProductSearchOperations {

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

        // find 를 먼저 수행한다. query.skip(0).limit(0) 은 원본 Query 객체를 변경(mutate)하므로
        // count 를 먼저 실행하면 이후 find 에서 pageable 의 skip/limit 이 유실되어 전체 건이 반환된다.
        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        long totalItems = mongoTemplate.count(query.skip(0).limit(0), ProductDocument.class, "products");

        return new PageImpl<>(content, pageable, totalItems);
    }

    @Override
    public List<ProductDocument> findNewProducts(int limit) {
        Query query = new Query(Criteria.where("status").ne("DELETED"))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "_id")))
                .limit(limit);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    @Override
    public List<ProductDocument> findPopularProducts(int limit) {
        Query query = new Query(Criteria.where("rating.count").gt(0))
                .with(Sort.by(Sort.Direction.DESC, "rating.count")
                        .and(Sort.by(Sort.Direction.DESC, "_id")))
                .limit(limit);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    @Override
    public Page<ProductDocument> searchProductsByCategoryIds(List<Long> categoryIds, Pageable pageable) {
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("categories.id").in(categoryIds));
        criteriaList.add(Criteria.where("status").ne("DELETED"));

        Criteria finalCriteria = new Criteria().andOperator(criteriaList.toArray(new Criteria[0]));

        Sort mappedSort = mapSortFields(pageable.getSort());
        Pageable mappedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), mappedSort);

        Query query = new Query(finalCriteria).with(mappedPageable);

        log.debug("MongoDB category products query: {}", query);

        // count 용으로는 pageable 이 적용되지 않은 별도 Query 를 사용한다.
        // (Query.skip/limit 은 원본 객체를 변경(mutate)하므로 동일 인스턴스를 재사용하면 find 의 페이징이 유실된다)
        long totalItems = mongoTemplate.count(new Query(finalCriteria), ProductDocument.class, "products");

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        return new PageImpl<>(content, pageable, totalItems);
    }

    /**
     * RDB ProductQueryRepository.toOrderSpecifiers 와 동일한 정렬 필드 계약을 적용한다.
     * createdAt / price(→price.basePrice) / name 만 허용하고, 그 외에는 IllegalArgumentException 을 던진다.
     * 페이징 일관성을 위해 _id tie-break 을 마지막에 추가한다.
     */
    private Sort mapSortFields(Sort sort) {
        List<Sort.Order> orders = new ArrayList<>();

        for (Sort.Order order : sort) {
            Sort.Direction direction = order.getDirection();
            switch (order.getProperty()) {
                case "createdAt" -> orders.add(new Sort.Order(direction, "createdAt"));
                case "price" -> orders.add(new Sort.Order(direction, "price.basePrice"));
                case "name" -> orders.add(new Sort.Order(direction, "name"));
                default -> throw new IllegalArgumentException("지원하지 않는 정렬 필드입니다: " + order.getProperty());
            }
        }

        orders.add(new Sort.Order(Sort.Direction.DESC, "_id"));

        return Sort.by(orders);
    }
}

