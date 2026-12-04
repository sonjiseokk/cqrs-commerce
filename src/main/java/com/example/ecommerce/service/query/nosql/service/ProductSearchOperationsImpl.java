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
            criteriaList.add(Criteria.where("price.basePrice").gte(command.getMinPrice()));
        }

        if (command.getMaxPrice() != null) {
            criteriaList.add(Criteria.where("price.basePrice").lte(command.getMaxPrice()));
        }

        if (command.getCategory() != null && !command.getCategory().isEmpty()) {
            criteriaList.add(Criteria.where("categories._id").in(command.getCategory()));
        }

        if (command.getSeller() != null) {
            criteriaList.add(Criteria.where("seller._id").is(command.getSeller()));
        }

        if (command.getBrand() != null) {
            criteriaList.add(Criteria.where("brand._id").is(command.getBrand()));
        }

        if (command.getInStock() != null) {
            criteriaList.add(Criteria.where("status").is(command.getInStock() ? "ACTIVE" : "OUT_OF_STOCK"));
        }

        if (command.getSearch() != null && !command.getSearch().isEmpty()) {
            Criteria searchCriteria = new Criteria().orOperator(
                    Criteria.where("name").regex(command.getSearch(), "i"),
                    Criteria.where("shortDescription").regex(command.getSearch(), "i"),
                    Criteria.where("fullDescription").regex(command.getSearch(), "i"),
                    Criteria.where("detail.materials").regex(command.getSearch(), "i")
            );
            criteriaList.add(searchCriteria);
        }

        if (command.getCreatedFrom() != null) {
            criteriaList.add(Criteria.where("createdAt").gte(command.getCreatedFrom().atStartOfDay()));
        }

        if (command.getCreatedTo() != null) {
            criteriaList.add(Criteria.where("createdAt").lt(command.getCreatedTo().plusDays(1).atStartOfDay()));
        }

        Criteria finalCriteria = new Criteria();
        if (!criteriaList.isEmpty()) {
            finalCriteria.andOperator(criteriaList.toArray(new Criteria[0]));
        }

        Query query = new Query(finalCriteria);

        log.debug("MongoDB query: {}", query);

        long totalItems = mongoTemplate.count(query, ProductDocument.class, "products");

        query.with(pageable);
        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        return new PageImpl<>(content, pageable, totalItems);
    }

    @Override
    public Page<ProductDocument> findLatestProducts(Pageable pageable) {
        Sort sort = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("_id")
        );
        return findActiveProducts(new Criteria(), pageable, sort);
    }

    @Override
    public Page<ProductDocument> findPopularProducts(Pageable pageable) {
        Sort sort = Sort.by(
                Sort.Order.desc("rating.count"),
                Sort.Order.desc("rating.average"),
                Sort.Order.desc("_id")
        );
        return findActiveProducts(new Criteria(), pageable, sort);
    }

    @Override
    public Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable) {
        Criteria categoryCriteria = Criteria.where("categories._id").in(categoryIds);
        Sort sort = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("_id")
        );
        return findActiveProducts(categoryCriteria, pageable, sort);
    }

    private Page<ProductDocument> findActiveProducts(Criteria additionalCriteria, Pageable pageable, Sort sort) {
        Criteria criteria = Criteria.where("status").is("ACTIVE");
        if (!additionalCriteria.getCriteriaObject().isEmpty()) {
            criteria = new Criteria().andOperator(criteria, additionalCriteria);
        }

        Query query = new Query(criteria);
        long totalItems = mongoTemplate.count(query, ProductDocument.class, "products");

        Pageable sortedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
        query.with(sortedPageable);
        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        return new PageImpl<>(content, sortedPageable, totalItems);
    }
}

