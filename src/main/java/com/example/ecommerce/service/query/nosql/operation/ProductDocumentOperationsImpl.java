package com.example.ecommerce.service.query.nosql.operation;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class ProductDocumentOperationsImpl implements ProductDocumentOperations {
    private final MongoTemplate mongoTemplate;
    @Override
    public ProductDocument findProductDocumentWithReferences(Long productId) {
        try {
            // 직접 Aggregation 파이프라인을 구성
            List<Document> pipeline = buildAggregatePipeline(productId);

            // MongoDB 에서 결과 조회
            Document result = mongoTemplate.getCollection("products")
                    .aggregate(pipeline)
                    .first();

            if (result == null) {
                return null;
            }

            // Document 에서 ProductDocument 로 변환
            ProductDocument productDocument = mongoTemplate.getConverter()
                    .read(ProductDocument.class, result);

            return productDocument;
        } catch (Exception e) {
            log.error("product document 찾기 실패: {}", e.getMessage(), e);

            return null;
        }
    }

    @Override
    public List<ProductDocument> findPopularProducts(int limit) {
        try {
            // 인기 상품 조회: popularCount 내림차순, createdAt 내림차순
            Query query = new Query(Criteria.where("status").is("ACTIVE"))
                    .with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "popularCount", "createdAt"))
                    .limit(limit);

            List<ProductDocument> documents = mongoTemplate.find(query, ProductDocument.class, "products");
            log.debug("Found {} popular products", documents.size());
            return documents;
        } catch (Exception e) {
            log.error("인기 상품 조회 실패: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<ProductDocument> findNewProducts(int limit) {
        try {
            // 최신 상품 조회: createdAt 내림차순
            Query query = new Query(Criteria.where("status").is("ACTIVE"))
                    .with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"))
                    .limit(limit);

            List<ProductDocument> documents = mongoTemplate.find(query, ProductDocument.class, "products");
            log.debug("Found {} new products", documents.size());
            return documents;
        } catch (Exception e) {
            log.error("최신 상품 조회 실패: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    @Override
    public Page<ProductDocument> findProductsByCategory(Long categoryId, Pageable pageable) {
        try {
            // 카테고리별 상품 조회: categories.id 로 필터링
            Query query = new Query(Criteria.where("categories.id").is(categoryId))
                    .with(pageable);

            long totalItems = mongoTemplate.count(query.skip(0).limit(0), ProductDocument.class, "products");
            List<ProductDocument> documents = mongoTemplate.find(query, ProductDocument.class, "products");

            return new PageImpl<>(documents, pageable, totalItems);
        } catch (Exception e) {
            log.error("카테고리별 상품 조회 실패: {}", e.getMessage(), e);
            return new PageImpl<>(new ArrayList<>(), pageable, 0);
        }
    }

    // 단일 상품을 위한 MongoDB Aggregation 파이프라인 구성
    private List<Document> buildAggregatePipeline(Long productId) {
        List<Document> pipeline = new ArrayList<>();

        // 상품 ID로 필터링
        pipeline.add(new Document("$match", new Document("_id", productId)));

        // 공통 Aggregation 추가
        pipeline.addAll(commonAggregatePipeline());

        return pipeline;
    }

    // 공통 MongoDB Aggregation 파이프라인 단계
    private List<Document> commonAggregatePipeline() {
        List<Document> pipeline = new ArrayList<>();

        // 1. 브랜드 정보 조인
        pipeline.add(new Document("$lookup",
                new Document("from", "brands")
                        .append("localField", "brand._id")
                        .append("foreignField", "_id")
                        .append("as", "brandDetails")));

        // 브랜드 정보 매핑
        pipeline.add(new Document("$addFields",
                new Document("brand",
                        new Document("$cond", Arrays.asList(
                                new Document("$gt", Arrays.asList(
                                        new Document("$size", "$brandDetails"), 0)),
                                new Document("$mergeObjects", Arrays.asList(
                                        "$brand",
                                        new Document("name", new Document("$arrayElemAt", Arrays.asList("$brandDetails.name", 0))),
                                        new Document("slug", new Document("$arrayElemAt", Arrays.asList("$brandDetails.slug", 0)))
                                )),
                                "$brand"
                        ))
                )));

        // 2. 판매자 정보 조인
        pipeline.add(new Document("$lookup",
                new Document("from", "sellers")
                        .append("localField", "seller._id")
                        .append("foreignField", "_id")
                        .append("as", "sellerDetails")));

        // 판매자 정보 매핑
        pipeline.add(new Document("$addFields",
                new Document("seller",
                        new Document("$cond", Arrays.asList(
                                new Document("$gt", Arrays.asList(
                                        new Document("$size", "$sellerDetails"), 0)),
                                new Document("$mergeObjects", Arrays.asList(
                                        "$seller",
                                        new Document("name", new Document("$arrayElemAt", Arrays.asList("$sellerDetails.name", 0)))
                                )),
                                "$seller"
                        ))
                )));

        // 3. 태그 정보 조인
        pipeline.add(new Document("$lookup",
                new Document("from", "tags")
                        .append("localField", "tags._id")
                        .append("foreignField", "_id")
                        .append("as", "tagDetails")));

        // 태그 정보 매핑
        pipeline.add(new Document("$addFields",
                new Document("tags",
                        new Document("$cond", Arrays.asList(
                                new Document("$isArray", "$tags"),
                                new Document("$map",
                                        new Document("input", "$tags")
                                                .append("as", "tag")
                                                .append("in",
                                                        new Document("$mergeObjects", Arrays.asList(
                                                                "$$tag",
                                                                new Document("$let",
                                                                        new Document("vars",
                                                                                new Document("matchedTag",
                                                                                        new Document("$arrayElemAt", Arrays.asList(
                                                                                                new Document("$filter",
                                                                                                        new Document("input", "$tagDetails")
                                                                                                                .append("as", "t")
                                                                                                                .append("cond",
                                                                                                                        new Document("$eq", Arrays.asList("$$t._id", "$$tag._id"))
                                                                                                                )
                                                                                                ),
                                                                                                0
                                                                                        ))
                                                                                )
                                                                        )
                                                                                .append("in",
                                                                                        new Document("$cond", Arrays.asList(
                                                                                                "$$matchedTag",
                                                                                                new Document()
                                                                                                        .append("name", "$$matchedTag.name")
                                                                                                        .append("slug", "$$matchedTag.slug"),
                                                                                                new Document()
                                                                                        ))
                                                                                )
                                                                )
                                                        ))
                                                )
                                ),
                                "$tags"
                        ))
                )));

        // 4. 카테고리 정보 조인
        pipeline.add(new Document("$lookup",
                new Document("from", "categories")
                        .append("localField", "categories._id")
                        .append("foreignField", "_id")
                        .append("as", "categoryDetails")));

        // 카테고리 정보 매핑
        pipeline.add(new Document("$addFields",
                new Document("categories",
                        new Document("$cond", Arrays.asList(
                                new Document("$isArray", "$categories"),
                                new Document("$map",
                                        new Document("input", "$categories")
                                                .append("as", "category")
                                                .append("in",
                                                        new Document("$mergeObjects", Arrays.asList(
                                                                "$$category",
                                                                new Document("$let",
                                                                        new Document("vars",
                                                                                new Document("matchedCategory",
                                                                                        new Document("$arrayElemAt", Arrays.asList(
                                                                                                new Document("$filter",
                                                                                                        new Document("input", "$categoryDetails")
                                                                                                                .append("as", "c")
                                                                                                                .append("cond",
                                                                                                                        new Document("$eq", Arrays.asList("$$c._id", "$$category._id"))
                                                                                                                )
                                                                                                ),
                                                                                                0
                                                                                        ))
                                                                                )
                                                                        )
                                                                                .append("in",
                                                                                        new Document("$cond", Arrays.asList(
                                                                                                "$$matchedCategory",
                                                                                                new Document()
                                                                                                        .append("name", "$$matchedCategory.name")
                                                                                                        .append("slug", "$$matchedCategory.slug")
                                                                                                        .append("parent", "$$matchedCategory.parent"),
                                                                                                new Document()
                                                                                        ))
                                                                                )
                                                                )
                                                        ))
                                                )
                                ),
                                "$categories"
                        ))
                )));

        // 5. 임시 조인 컬렉션 제거
        pipeline.add(new Document("$project",
                new Document("brandDetails", 0)
                        .append("sellerDetails", 0)
                        .append("categoryDetails", 0)
                        .append("tagDetails", 0)));

        return pipeline;
    }
}
