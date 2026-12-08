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

        long totalItems = mongoTemplate.count(query.skip(0).limit(0), ProductDocument.class, "products");

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        return new PageImpl<>(content, pageable, totalItems);
    }

    @Override
    public List<ProductDocument> findNewProducts(int limit) {
        // 최신 상품: 활성 상품 중 createdAt 내림차순 (동률 시 id 내림차순)
        Query query = new Query(Criteria.where("status").is("ACTIVE"))
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")))
                .limit(limit);

        log.debug("MongoDB new products query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    @Override
    public List<ProductDocument> findPopularProducts(int limit) {
        // 인기 상품: 활성 상품 중 리뷰 수(rating.count) 내림차순
        // rating이 누락된 문서는 정렬 시 후순위로 배치됨 (수용)
        Query query = new Query(Criteria.where("status").is("ACTIVE"))
                .with(Sort.by(
                        Sort.Order.desc("rating.count"),
                        Sort.Order.desc("rating.average"),
                        Sort.Order.desc("id")
                ))
                .limit(limit);

        log.debug("MongoDB popular products query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    @Override
    public Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable) {
        // 카테고리 문서의 중첩 경로는 categories._id (Spring Data가 중첩 id를 _id로 매핑)
        Criteria criteria = Criteria.where("categories._id").in(categoryIds)
                .and("status").is("ACTIVE");

        // count용과 find용 Query를 별개로 생성 (skip/limit 유출 방지)
        Query countQuery = new Query(criteria);
        long totalItems = mongoTemplate.count(countQuery, ProductDocument.class, "products");

        Query findQuery = new Query(criteria).with(pageable);
        List<ProductDocument> content = mongoTemplate.find(findQuery, ProductDocument.class, "products");

        log.debug("MongoDB category products query: {}, total: {}", findQuery, totalItems);

        return new PageImpl<>(content, pageable, totalItems);
    }
}

