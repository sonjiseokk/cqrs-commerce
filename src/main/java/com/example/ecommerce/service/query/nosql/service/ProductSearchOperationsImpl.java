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
            criteriaList.add(Criteria.where("categories.id").in(command.getCategory()));
        }

        if (command.getSeller() != null) {
            criteriaList.add(Criteria.where("seller.id").is(command.getSeller()));
        }

        if (command.getBrand() != null) {
            criteriaList.add(Criteria.where("brand.id").is(command.getBrand()));
        }

        if (command.getInStock() != null) {
            // ProductDocument에는 재고 수량 필드가 없으므로 status 기반으로 재해석
            // inStock=true → ACTIVE, inStock=false → OUT_OF_STOCK
            String status = Boolean.TRUE.equals(command.getInStock()) ? "ACTIVE" : "OUT_OF_STOCK";
            criteriaList.add(Criteria.where("status").is(status));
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
        Query query = new Query()
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")))
                .limit(limit);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    @Override
    public List<ProductDocument> findPopularProducts(int limit) {
        // 리뷰 수(rating.count) 기준 인기 정렬, 리뷰 0개 상품 제외
        Query query = new Query(Criteria.where("rating.count").gt(0))
                .with(Sort.by(Sort.Order.desc("rating.count"), Sort.Order.desc("id")))
                .limit(limit);

        return mongoTemplate.find(query, ProductDocument.class, "products");
    }

    @Override
    public Page<ProductDocument> findProductsByCategoryIds(List<Long> categoryIds, Pageable pageable) {
        Query query = new Query(Criteria.where("categories.id").in(categoryIds))
                .with(mapToDocumentSort(pageable));

        long totalItems = mongoTemplate.count(query.skip(0).limit(0), ProductDocument.class, "products");

        List<ProductDocument> content = mongoTemplate.find(
                query.limit(pageable.getPageSize()).skip(pageable.getOffset()),
                ProductDocument.class,
                "products"
        );

        return new PageImpl<>(content, pageable, totalItems);
    }

    /**
     * 클라이언트 정렬 파라미터를 ProductDocument의 실제 필드 경로로 매핑한다.
     * 미지원 필드는 무시하고, 유효한 정렬이 없으면 createdAt 내림차순을 기본으로 사용한다.
     */
    private Sort mapToDocumentSort(Pageable pageable) {
        List<Sort.Order> orders = new ArrayList<>();

        for (Sort.Order order : pageable.getSort()) {
            String field = switch (order.getProperty()) {
                case "createdAt" -> "createdAt";
                case "name" -> "name";
                case "id" -> "id";
                case "price" -> "price.basePrice";
                case "rating" -> "rating.average";
                case "reviewCount" -> "rating.count";
                default -> null; // 미지원 정렬 필드는 무시 (중첩 객체 정렬 오류 방지)
            };
            if (field != null) {
                orders.add(new Sort.Order(order.getDirection(), field));
            }
        }

        if (orders.isEmpty()) {
            orders.add(new Sort.Order(Sort.Direction.DESC, "createdAt"));
        }

        return Sort.by(orders);
    }
}

