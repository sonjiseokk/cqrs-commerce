package com.example.ecommerce.service.query.discovery;

import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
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
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@link ProductDiscoveryQueryHandler}의 MongoDB 기반 구현체.
 * <p>
 * CDC로 적재된 {@link ProductDocument}(collection: products)를 조회하며,
 * 정렬·필터는 반드시 ProductDocument의 중첩 프로퍼티 경로
 * ("rating.count", "rating.average", "createdAt", "id")를 사용한다.
 * Spring Data가 id → _id 를 자동 매핑하므로 원시 "_id" 문자열을 쓰지 않는다.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ProductDiscoveryNoSqlService implements ProductDiscoveryQueryHandler {

    private final MongoTemplate mongoTemplate;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final CategoryDocumentRepository categoryDocumentRepository;

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts(ProductDiscoveryQuery.GetPopularProducts query) {
        log.debug("인기 상품 조회 시작 (limit={})", ProductDiscoveryQuery.DISCOVERY_LIMIT);

        // 삭제 제외 + 리뷰가 있는 상품만 대상
        Query mongoQuery = Query.query(
                Criteria.where("status").ne("DELETED").and("rating.count").gt(0));

        // 타이브레이커: rating.count desc → rating.average desc → id desc
        Sort sort = Sort.by(
                Sort.Order.desc("rating.count"),
                Sort.Order.desc("rating.average"),
                Sort.Order.desc("id"));
        mongoQuery.with(sort).limit(ProductDiscoveryQuery.DISCOVERY_LIMIT);

        List<ProductDocument> docs = mongoTemplate.find(mongoQuery, ProductDocument.class);

        return docs.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getNewProducts(ProductDiscoveryQuery.GetNewProducts query) {
        log.debug("최신 상품 조회 시작 (limit={})", ProductDiscoveryQuery.DISCOVERY_LIMIT);

        // 삭제된 상품만 제외
        Query mongoQuery = Query.query(Criteria.where("status").ne("DELETED"));

        // 타이브레이커: createdAt desc → id desc
        Sort sort = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id"));
        mongoQuery.with(sort).limit(ProductDiscoveryQuery.DISCOVERY_LIMIT);

        List<ProductDocument> docs = mongoTemplate.find(mongoQuery, ProductDocument.class);

        return docs.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public Page<ProductDto.ProductSummary> getCategoryProducts(ProductDiscoveryQuery.GetCategoryProducts query) {
        log.debug("카테고리별 상품 조회 시작 (categoryId={}, includeSubcategories={}, page={}, size={}, sort={})",
                query.categoryId(), query.includeSubcategories(), query.page(), query.size(), query.sort());

        // 1. 카테고리 존재 확인 — 없으면 빈 페이지 반환 (RDB의 null 반환 quirk를 복제하지 않는다)
        if (categoryDocumentRepository.findById(query.categoryId()).isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), PageRequest.of(query.page(), query.size()), 0);
        }

        // 2. 비재귀 하위 카테고리 수집 — 대상 ID 집합 = 자기자신 + 직접 자식만 (재귀 금지)
        Set<Long> categoryIds = new HashSet<>();
        categoryIds.add(query.categoryId());
        if (query.includeSubcategories()) {
            categoryDocumentRepository.findByParentId(query.categoryId()).stream()
                    .map(CategoryDocument::getId)
                    .forEach(categoryIds::add);
        }

        // 3. 삭제 제외 + 카테고리 ID 집합 필터 (중첩 경로 categories.id)
        Query mongoQuery = Query.query(
                Criteria.where("status").ne("DELETED").and("categories.id").in(categoryIds));

        // 4. 정렬 화이트리스트 + id 타이브레이커로 결정적 페이징 보장
        ProductDiscoveryQuery.SortField sortField = ProductDiscoveryQuery.SortField.resolveOrDefault(query.sort());
        Sort sort = Sort.by(
                Sort.Order.by(sortField.documentPath()).with(sortField.defaultDirection()),
                Sort.Order.desc("id"));

        // 5. 페이징 (page는 0-based)
        Pageable pageable = PageRequest.of(query.page(), query.size(), sort);

        // 6. 실행 + 매핑 (Page.map은 페이징 메타데이터 보존)
        return mongoTemplate.find(mongoQuery, ProductDocument.class, pageable)
                .map(productNoSqlMapper::toProductSummaryDto);
    }
}