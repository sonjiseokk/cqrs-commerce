package com.example.ecommerce.service.query.nosql.sync.handler.document;

import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductPopularityDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductLatestDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductByCategoryDocument;
import com.example.ecommerce.service.query.nosql.repository.ProductDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductPopularityRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductLatestRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductByCategoryRepository;
import com.example.ecommerce.service.query.nosql.sync.CdcEvent;
import com.example.ecommerce.service.query.nosql.sync.handler.ProductDocumentModelEventHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class ProductDMEHandler extends ProductDocumentModelEventHandler {

    private final ProductDocumentRepository productDocumentRepository;
    private final ProductPopularityRepository popularityRepository;
    private final ProductLatestRepository latestRepository;
    private final ProductByCategoryRepository categoryRepository;

    public ProductDMEHandler(
            ObjectMapper objectMapper,
            ProductDocumentRepository productDocumentRepository,
            ProductPopularityRepository popularityRepository,
            ProductLatestRepository latestRepository,
            ProductByCategoryRepository categoryRepository) {
        super(objectMapper);
        this.productDocumentRepository = productDocumentRepository;
        this.popularityRepository = popularityRepository;
        this.latestRepository = latestRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    protected String getSupportedTable() {
        return "products";
    }

    @Override
    public void handle(CdcEvent event) {
        if (event.isDelete()) {
            handleDelete(event);
        } else {
            handleCreateOrUpdate(event);
        }
    }

    private void handleDelete(CdcEvent event) {
        Map<String, Object> data = event.getBeforeData();
        if (data == null || !data.containsKey("id")) {
            return;
        }

        Long productId = getLongValue(data, "id");
        
        // ProductDocument 삭제
        productDocumentRepository.deleteById(productId);
        
        // ProductPopularityDocument 삭제
        popularityRepository.deleteById(productId);
        
        // ProductLatestDocument 삭제
        latestRepository.deleteById(productId);
        
        // ProductByCategoryDocument 삭제 (해당 카테고리의 모든 문서)
        List<ProductByCategoryDocument> categoryDocs = categoryRepository.findByProductId(productId);
        categoryDocs.forEach(doc -> categoryRepository.deleteById(doc.getId()));
        
        log.info("Deleted product documents for productId: {}", productId);
    }

    private void handleCreateOrUpdate(CdcEvent event) {
        Map<String, Object> data = event.getAfterData();
        if (data == null || !data.containsKey("id")) {
            return;
        }

        Long productId = getLongValue(data, "id");

        // 기존 문서 조회 또는 신규 생성
        ProductDocument document = productDocumentRepository.findById(productId)
                .orElse(ProductDocument.builder().id(productId).build());

        // 기본 정보 업데이트
        document.setName(getStringValue(data, "name"));
        document.setSlug(getStringValue(data, "slug"));
        document.setShortDescription(getStringValue(data, "short_description"));
        document.setFullDescription(getStringValue(data, "full_description"));
        document.setStatus(getStringValue(data, "status"));

        // 날짜 필드 처리
        if (data.containsKey("created_at")) {
            document.setCreatedAt(parseTimestampToLocalDateTime(data.get("created_at")));
        }

        if (data.containsKey("updated_at")) {
            document.setUpdatedAt(parseTimestampToLocalDateTime(data.get("updated_at")));
        }

        // 판매자 정보 설정
        if (data.containsKey("seller_id") && data.get("seller_id") != null) {
            Long sellerId = getLongValue(data, "seller_id");
            if (document.getSeller() == null) {
                document.setSeller(ProductDocument.SellerInfo.builder()
                        .id(sellerId)
                        .build());
            } else {
                document.getSeller().setId(sellerId);
            }
        }

        // 브랜드 정보 설정
        if (data.containsKey("brand_id") && data.get("brand_id") != null) {
            Long brandId = getLongValue(data, "brand_id");
            if (document.getBrand() == null) {
                document.setBrand(ProductDocument.BrandInfo.builder()
                        .id(brandId)
                        .build());
            } else {
                document.getBrand().setId(brandId);
            }
        }

        // 저장
        productDocumentRepository.save(document);
        log.info("Saved product document: {}", productId);

        // 인기 Document 동기화
        syncProductPopularity(productId, data);
        
        // 최신 Document 동기화
        syncProductLatest(productId, data);
        
        // 카테고리별 Document 동기화
        syncProductByCategory(productId, data);
    }

    private void syncProductPopularity(Long productId, Map<String, Object> data) {
        ProductPopularityDocument popularityDoc = popularityRepository.findById(productId)
                .orElse(ProductPopularityDocument.builder()
                        .id(productId)
                        .viewCount(0)
                        .saleCount(0)
                        .averageRating(0.0)
                        .reviewCount(0)
                        .build());

        popularityDoc.setName(getStringValue(data, "name"));
        popularityDoc.setSlug(getStringValue(data, "slug"));
        popularityDoc.setStatus(getStringValue(data, "status"));

        // 리뷰 정보에서 평점 업데이트 (ProductDocument 의 rating 필드에서 추출)
        if (data.containsKey("rating")) {
            Object ratingObj = data.get("rating");
            if (ratingObj instanceof Map) {
                Map<String, Object> ratingMap = (Map<String, Object>) ratingObj;
                if (ratingMap.containsKey("average")) {
                    Object avgObj = ratingMap.get("average");
                    if (avgObj instanceof Number) {
                        popularityDoc.setAverageRating(((Number) avgObj).doubleValue());
                    }
                }
                if (ratingMap.containsKey("count")) {
                    Object countObj = ratingMap.get("count");
                    if (countObj instanceof Number) {
                        popularityDoc.setReviewCount(((Number) countObj).intValue());
                    }
                }
            }
        }

        popularityDoc.setUpdatedAt(LocalDateTime.now());
        popularityRepository.save(popularityDoc);
        log.debug("Synced ProductPopularityDocument for productId: {}", productId);
    }

    private void syncProductLatest(Long productId, Map<String, Object> data) {
        ProductLatestDocument latestDoc = latestRepository.findById(productId)
                .orElse(ProductLatestDocument.builder()
                        .id(productId)
                        .build());

        latestDoc.setName(getStringValue(data, "name"));
        latestDoc.setSlug(getStringValue(data, "slug"));
        latestDoc.setStatus(getStringValue(data, "status"));
        latestDoc.setSellerId(getLongValue(data, "seller_id"));
        latestDoc.setBrandId(getLongValue(data, "brand_id"));

        // 날짜 정보
        if (data.containsKey("created_at")) {
            LocalDateTime createdAt = parseTimestampToLocalDateTime(data.get("created_at"));
            latestDoc.setCreatedAt(createdAt);
            latestDoc.setCreatedAtIndex(createdAt);
        }

        if (data.containsKey("updated_at")) {
            LocalDateTime updatedAt = parseTimestampToLocalDateTime(data.get("updated_at"));
            latestDoc.setUpdatedAt(updatedAt);
            latestDoc.setUpdatedAtIndex(updatedAt);
        }

        // 리뷰 정보에서 평점 업데이트
        if (data.containsKey("rating")) {
            Object ratingObj = data.get("rating");
            if (ratingObj instanceof Map) {
                Map<String, Object> ratingMap = (Map<String, Object>) ratingObj;
                if (ratingMap.containsKey("average")) {
                    Object avgObj = ratingMap.get("average");
                    if (avgObj instanceof Number) {
                        latestDoc.setAverageRating(((Number) avgObj).doubleValue());
                    }
                }
                if (ratingMap.containsKey("count")) {
                    Object countObj = ratingMap.get("count");
                    if (countObj instanceof Number) {
                        latestDoc.setReviewCount(((Number) countObj).intValue());
                    }
                }
            }
        }

        latestDoc.setUpdatedAt(LocalDateTime.now());
        latestRepository.save(latestDoc);
        log.debug("Synced ProductLatestDocument for productId: {}", productId);
    }

    private void syncProductByCategory(Long productId, Map<String, Object> data) {
        // 카테고리 정보 추출
        if (data.containsKey("categories")) {
            Object categoriesObj = data.get("categories");
            if (categoriesObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> categories = (List<Map<String, Object>>) categoriesObj;
                
                for (Map<String, Object> category : categories) {
                    if (category.containsKey("id")) {
                        Long categoryId = getLongValue(category, "id");
                        syncProductByCategoryDocument(productId, categoryId, data, category);
                    }
                }
            }
        }
    }

    private void syncProductByCategoryDocument(Long productId, Long categoryId, 
                                                Map<String, Object> data, Map<String, Object> category) {
        String id = ProductByCategoryDocument.generateId(categoryId, productId);
        
        ProductByCategoryDocument categoryDoc = categoryRepository.findById(id)
                .orElse(ProductByCategoryDocument.builder()
                        .id(id)
                        .categoryId(categoryId)
                        .productId(productId)
                        .build());

        categoryDoc.setProductName(getStringValue(data, "name"));
        categoryDoc.setProductSlug(getStringValue(data, "slug"));
        categoryDoc.setProductStatus(getStringValue(data, "status"));
        categoryDoc.setSellerId(getLongValue(data, "seller_id"));
        categoryDoc.setBrandId(getLongValue(data, "brand_id"));

        // 가격 정보
        if (data.containsKey("price")) {
            Object priceObj = data.get("price");
            if (priceObj instanceof Map) {
                Map<String, Object> priceMap = (Map<String, Object>) priceObj;
                if (priceMap.containsKey("base_price")) {
                    Object basePriceObj = priceMap.get("base_price");
                    if (basePriceObj instanceof Number) {
                        categoryDoc.setBasePrice(((Number) basePriceObj).doubleValue());
                    }
                }
                if (priceMap.containsKey("sale_price")) {
                    Object salePriceObj = priceMap.get("sale_price");
                    if (salePriceObj instanceof Number) {
                        categoryDoc.setSalePrice(((Number) salePriceObj).doubleValue());
                    }
                }
                if (priceMap.containsKey("currency")) {
                    categoryDoc.setCurrency(getStringValue(priceMap, "currency"));
                }
            }
        }

        // 카테고리 정보
        if (category.containsKey("name")) {
            categoryDoc.setProductName(getStringValue(category, "name"));
        }

        // 리뷰 정보
        if (data.containsKey("rating")) {
            Object ratingObj = data.get("rating");
            if (ratingObj instanceof Map) {
                Map<String, Object> ratingMap = (Map<String, Object>) ratingObj;
                if (ratingMap.containsKey("average")) {
                    Object avgObj = ratingMap.get("average");
                    if (avgObj instanceof Number) {
                        categoryDoc.setProductRating(((Number) avgObj).doubleValue());
                    }
                }
                if (ratingMap.containsKey("count")) {
                    Object countObj = ratingMap.get("count");
                    if (countObj instanceof Number) {
                        categoryDoc.setProductReviewCount(((Number) countObj).intValue());
                    }
                }
            }
        }

        categoryRepository.save(categoryDoc);
        log.debug("Synced ProductByCategoryDocument for categoryId: {}, productId: {}", categoryId, productId);
    }
}
