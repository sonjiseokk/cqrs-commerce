package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductSearchOperationsImpl implements ProductSearchOperations {

    private static final String STATUS_DELETED = "DELETED";

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ProductDocument> searchProductsByConditions(ProductQuery.ListProducts command) {
        Pageable pageable = command.getPagination().toPageable();

        List<Criteria> criteriaList = new ArrayList<>();

        // 소프트 삭제된 상품은 항상 제외한다.
        // RDB의 Product 엔티티 @Where(clause = "status != 'DELETED'") 전역 적용과 parity를 유지하며,
        // status=DELETED를 명시적으로 요청한 경우에도 빈 결과를 반환하는 것은 RDB와 동일한 동작이다.
        criteriaList.add(Criteria.where("status").ne(STATUS_DELETED));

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

        // inStock 필터는 v1에서 무시한다 (RDB ProductQueryRepository.search()의 inStockCond 주석 처리 상태와 parity).
        // 필요 시 optionGroups[].options[].stock 기반 elemMatch로 구현 가능하므로 후속 과제로 기록한다.
        if (command.getInStock() != null) {
            log.debug("inStock 필터는 현재 지원되지 않아 무시됩니다: {}", command.getInStock());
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

        // ProductDocument.createdAt은 LocalDateTime이므로 LocalDate 경계를 일간 datetime 범위로 변환한다.
        if (command.getCreatedFrom() != null) {
            LocalDateTime createdFrom = command.getCreatedFrom().atStartOfDay();
            criteriaList.add(Criteria.where("createdAt").gte(createdFrom));
        }

        if (command.getCreatedTo() != null) {
            LocalDateTime createdTo = command.getCreatedTo().plusDays(1).atStartOfDay().minusSeconds(1);
            criteriaList.add(Criteria.where("createdAt").lte(createdTo));
        }

        Criteria finalCriteria = new Criteria();
        if (!criteriaList.isEmpty()) {
            finalCriteria.andOperator(criteriaList.toArray(new Criteria[0]));
        }

        // 정렬 필드는 공유 리졸버를 통해 중첩 경로로 매핑한다 (price -> price.basePrice 등).
        // Query.with(pageable)에 의존하지 않고 명시적 Sort + skip/limit로 구성한다.
        Sort mongoSort = ProductSortResolver.resolve(pageable.getSort());

        Query countQuery = new Query(finalCriteria);
        long totalItems = mongoTemplate.count(countQuery, ProductDocument.class, "products");

        Query query = new Query(finalCriteria)
                .with(mongoSort)
                .skip((int) pageable.getOffset())
                .limit(pageable.getPageSize());

        log.debug("MongoDB query: {}", query);

        List<ProductDocument> content = mongoTemplate.find(query, ProductDocument.class, "products");

        return new PageImpl<>(content, pageable, totalItems);
    }
}