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

    private static final String COLLECTION = "products";
    private static final String STATUS_DELETED = "DELETED";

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

        long totalItems = mongoTemplate.count(query.skip(0).limit(0), ProductDocument.class, COLLECTION);

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, COLLECTION);

        return new PageImpl<>(content, pageable, totalItems);
    }

    /**
     * 인기 상품 조회
     * - status NE "DELETED"
     * - 정렬: rating.average DESC, rating.count DESC (고정)
     */
    @Override
    public Page<ProductDocument> searchPopularProducts(ProductQuery.PopularProducts query) {
        int page = Math.max(query.getPage(), 1);
        int size = query.getSize() > 0 ? query.getSize() : 10;
        Pageable pageable = PageRequest.of(page - 1, size);

        Criteria criteria = Criteria.where("status").ne(STATUS_DELETED);

        // 인기 정렬: 평점 DESC, 리뷰수 DESC
        Sort sort = Sort.by(
                Sort.Order.desc("rating.average"),
                Sort.Order.desc("rating.count")
        );

        Query queryObj = new Query(criteria).with(pageable).with(sort);

        log.debug("MongoDB popular products query: {}", queryObj);

        long totalItems = mongoTemplate.count(queryObj.skip(0).limit(0), ProductDocument.class, COLLECTION);
        List<ProductDocument> content = mongoTemplate.find(queryObj, ProductDocument.class, COLLECTION);

        return new PageImpl<>(content, pageable, totalItems);
    }

    /**
     * 최신 상품 조회
     * - status NE "DELETED"
     * - 정렬: createdAt DESC (고정)
     */
    @Override
    public Page<ProductDocument> searchLatestProducts(ProductQuery.LatestProducts query) {
        int page = Math.max(query.getPage(), 1);
        int size = query.getSize() > 0 ? query.getSize() : 10;
        Pageable pageable = PageRequest.of(page - 1, size);

        Criteria criteria = Criteria.where("status").ne(STATUS_DELETED);

        Sort sort = Sort.by(Sort.Order.desc("createdAt"));

        Query queryObj = new Query(criteria).with(pageable).with(sort);

        log.debug("MongoDB latest products query: {}", queryObj);

        long totalItems = mongoTemplate.count(queryObj.skip(0).limit(0), ProductDocument.class, COLLECTION);
        List<ProductDocument> content = mongoTemplate.find(queryObj, ProductDocument.class, COLLECTION);

        return new PageImpl<>(content, pageable, totalItems);
    }

    /**
     * 카테고리별 상품 조회
     * - status NE "DELETED"
     * - categories.id IN [categoryIds]
     * - 페이징/정렬: PaginationRequest 재사용
     */
    @Override
    public Page<ProductDocument> searchCategoryProducts(ProductQuery.CategoryProducts query, List<Long> categoryIds) {
        Pageable pageable = query.getPagination().toPageable();

        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("status").ne(STATUS_DELETED));

        if (categoryIds != null && !categoryIds.isEmpty()) {
            criteriaList.add(Criteria.where("categories.id").in(categoryIds));
        }

        Criteria finalCriteria = new Criteria().andOperator(criteriaList.toArray(new Criteria[0]));

        Query queryObj = new Query(finalCriteria).with(pageable);

        log.debug("MongoDB category products query: {}", queryObj);

        long totalItems = mongoTemplate.count(queryObj.skip(0).limit(0), ProductDocument.class, COLLECTION);
        List<ProductDocument> content = mongoTemplate.find(queryObj, ProductDocument.class, COLLECTION);

        return new PageImpl<>(content, pageable, totalItems);
    }
}


