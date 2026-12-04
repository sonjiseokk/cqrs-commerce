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
import org.springframework.data.domain.Sort.Order;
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

    private static final String PRODUCTS_COLLECTION = "products";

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
     * 인기 상품 조회.
     * - status != "DELETED" 이고 rating 이 존재하는 상품만 대상
     * - 고정 정렬: rating.count desc, rating.average desc, createdAt desc
     * - 클라이언트 sort 파라미터는 무시
     */
    @Override
    public Page<ProductDocument> findPopularProducts(Pageable pageable) {
        Criteria criteria = new Criteria().andOperator(
                Criteria.where("status").ne("DELETED"),
                Criteria.where("rating").ne(null)
        );
        Sort sort = Sort.by(
                Order.desc("rating.count"),
                Order.desc("rating.average"),
                Order.desc("createdAt")
        );
        return queryPage(criteria, sort, pageable, true);
    }

    /**
     * 최신 상품 조회.
     * - status != "DELETED" 인 상품만 대상
     * - 고정 정렬: createdAt desc, id desc (tie-break)
     * - 클라이언트 sort 파라미터는 무시
     */
    @Override
    public Page<ProductDocument> findLatestProducts(Pageable pageable) {
        Criteria criteria = Criteria.where("status").ne("DELETED");
        Sort sort = Sort.by(Order.desc("createdAt"), Order.desc("id"));
        return queryPage(criteria, sort, pageable, true);
    }

    /**
     * 카테고리별 상품 조회.
     * - 전달받은 categoryIds 에 속하는 상품 조회 (categories.id 배열 매칭)
     * - status != "DELETED" 필터 적용
     * - 정렬은 pageable 의 sort 를 따름 (기본 createdAt desc)
     */
    @Override
    public Page<ProductDocument> findProductsByCategory(List<Long> categoryIds, Pageable pageable) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        Criteria criteria = new Criteria().andOperator(
                Criteria.where("categories.id").in(categoryIds),
                Criteria.where("status").ne("DELETED")
        );
        return queryPage(criteria, null, pageable, false);
    }

    /**
     * 공통 페이징 조회 헬퍼.
     *
     * @param fixedSort     null 이 아니면 고정 정렬 사용(클라이언트 sort 무시), null 이면 pageable 의 sort 사용
     * @param ignorePageableSort 고정 정렬 사용 시 pageable 의 sort 를 제거한 unsorted pageable 로 find
     */
    private Page<ProductDocument> queryPage(Criteria criteria, Sort fixedSort, Pageable pageable, boolean ignorePageableSort) {
        // count 는 criteria-only 별도 Query (기존 skip/limit mutation 버그 회피)
        long total = mongoTemplate.count(new Query(criteria), ProductDocument.class, PRODUCTS_COLLECTION);

        Pageable findPageable = ignorePageableSort
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
                : pageable;

        Query findQuery = new Query(criteria).with(findPageable);
        if (fixedSort != null) {
            findQuery.with(fixedSort);
        }

        List<ProductDocument> content = mongoTemplate.find(findQuery, ProductDocument.class, PRODUCTS_COLLECTION);

        return new PageImpl<>(content, findPageable, total);
    }
}
</parameter>
<parameter=filePath>
C:\Workspace\30. Project\테스트\1.backend\glm5.2-fp4\high-5\src\main\java\com\example\ecommerce\service\query\nosql\service\ProductSearchOperationsImpl.java
</parameter>
</invoke>