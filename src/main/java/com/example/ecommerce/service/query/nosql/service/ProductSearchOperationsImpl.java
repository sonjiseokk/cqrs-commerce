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

    /**
     * 최신 Product 조회.
     * RDB getNewProducts 기준(orderBy createdAt desc, id desc)과 동일 의미.
     * status 필터는 RDB와 동일하게 적용하지 않는다.
     */
    @Override
    public List<ProductDocument> findNewProducts(int limit) {
        Query query = new Query()
                .with(Sort.by(Sort.Direction.DESC, "createdAt", "id"))
                .limit(limit);

        log.debug("MongoDB findNewProducts query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    /**
     * 인기 Product 조회.
     * RDB getPopularProducts 기준(review count desc)과 동일 의미로, rating.count desc를 사용한다.
     * 동점 시 rating.average desc, 그 다음 id desc로 tie-break.
     * rating이 null인 문서는 MongoDB Sort에서 null이 가장 낮게 취급되어 자연히 하단에 배치된다.
     */
    @Override
    public List<ProductDocument> findPopularProducts(int limit) {
        Query query = new Query()
                .with(Sort.by(
                        Sort.Order.desc("rating.count"),
                        Sort.Order.desc("rating.average"),
                        Sort.Order.desc("id")
                ))
                .limit(limit);

        log.debug("MongoDB findPopularProducts query: {}", query);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    /**
     * 카테고리 ID 목록에 속하는 Product 조회 (페이징).
     * products 컬렉션의 중첩 스키마 경로(categories._id)를 기준으로 필터링한다.
     */
    @Override
    public Page<ProductDocument> findProductsByCategory(List<Long> categoryIds, Pageable pageable) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        Criteria criteria = Criteria.where("categories._id").in(categoryIds);
        Query query = new Query(criteria).with(pageable);

        log.debug("MongoDB findProductsByCategory query: {}", query);

        long totalItems = mongoTemplate.count(
                new Query(criteria), ProductDocument.class, "products");

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        return new PageImpl<>(content, pageable, totalItems);
    }
}

