package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.ProductQuery;
import com.example.ecommerce.service.query.ProductQueryHandler;
import com.example.ecommerce.service.query.nosql.entity.BrandDocument;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.entity.SellerDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductNoSqlQueryService implements ProductQueryHandler {
    private final ProductDocumentOperations productDocumentOperations;
    private final SellerDocumentRepository sellerDocumentRepository;
    private final ProductNoSqlMapper productNoSqlMapper;
    private final BrandDocumentRepository brandDocumentRepository;
    private final ProductSearchOperations productSearchOperations;
    private final MongoTemplate mongoTemplate;
    private final CategoryDocumentRepository categoryDocumentRepository;

    @Override
    public ProductResponse.GetProductList getProducts(ProductQuery.ListProducts query) {
        Page<ProductDocument> productDocuments = productSearchOperations.searchProductsByConditions(query);

        List<ProductDto.ProductSummary> productSummaries = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        long totalItems = productDocuments.getTotalElements();
        int totalPages = productDocuments.getTotalPages();
        int currentPage = productDocuments.getNumber() + 1;
        int perPage = productDocuments.getNumberOfElements();

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(currentPage)
                .perPage(perPage)
                .build();

        return ProductResponse.GetProductList.builder()
                .items(productSummaries)
                .pagination(paginationInfo)
                .build();
    }

    @Override
    public ProductDto.ProductDetail getProduct(ProductQuery.GetProduct query) {
        Long productId = query.getProductId();

        // MongoDB에서 상품 정보 조회 (Aggregation을 이용한 단일 쿼리로 조인)
        ProductDocument productDocument = productDocumentOperations.findProductDocumentWithReferences(productId);

        // 없는 경우 예외 처리
        if (productDocument == null) {
            throw new ResourceNotFoundException("product", productId);
        }

        // MongoDB에서 Seller 정보 조회
        SellerDocument sellerDocument = sellerDocumentRepository.findById(productDocument.getSeller().getId()).orElseThrow(
                () -> new ResourceNotFoundException("SellerDocument", productDocument.getSeller().getId())
        );

        // MongoDB에서 Brand 정보 조회
        BrandDocument brandDocument = brandDocumentRepository.findById(productDocument.getBrand().getId()).orElseThrow(
                () -> new ResourceNotFoundException("SellerDocument", productDocument.getBrand().getId())
        );

        return productNoSqlMapper.toProductDetailDto(productDocument, sellerDocument, brandDocument);

    }

    @Override
    public List<ProductDto.ProductSummary> getNewProducts() {
        // RDB 기준: createdAt desc, id desc 정렬 + limit 5 (Product 엔티티 @Where → status != DELETED 필터)
        Query query = new Query(Criteria.where("status").ne("DELETED"))
                .with(Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("_id")
                ))
                .limit(5);

        List<ProductDocument> documents = mongoTemplate.find(query, ProductDocument.class, "products");

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        // RDB 기준: 리뷰 수 desc 정렬 + limit 5, 리뷰가 있는 상품만 (rating.count >= 1, rating 부재 시 제외)
        Query query = new Query(new Criteria().andOperator(
                        Criteria.where("status").ne("DELETED"),
                        Criteria.where("rating.count").gte(1)
                ))
                .with(Sort.by(
                        Sort.Order.desc("rating.count"),
                        Sort.Order.desc("_id")
                ))
                .limit(5);

        List<ProductDocument> documents = mongoTemplate.find(query, ProductDocument.class, "products");

        return documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    public ProductResponse.CategoryProducts getCategoryProducts(CategoryQuery.CategoryProducts query) {
        Long categoryId = query.getCategoryId();

        // 1. 카테고리 조회 (없으면 404)
        CategoryDocument categoryDocument = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 2. 카테고리 ID 목록 수집 (includeSubCategories=true 시 하위 카테고리 1단계 확장)
        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        if (query.isIncludeSubCategories() && categoryDocument.getChildren() != null) {
            categoryDocument.getChildren().forEach(child -> categoryIds.add(child.getId()));
        }

        // 3. 정렬 매핑 + 페이지네이션
        Pageable pageable = query.getRequest().toPageable();
        Sort mongoSort = toMongoSort(pageable.getSort());
        Pageable remappedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), mongoSort);

        // 공통 필터: categories.id IN (categoryIds) AND status != DELETED
        Criteria criteria = new Criteria().andOperator(
                Criteria.where("categories.id").in(categoryIds),
                Criteria.where("status").ne("DELETED")
        );

        // 4. count (skip/limit 없는 별도 Query)
        long totalItems = mongoTemplate.count(new Query(criteria), ProductDocument.class, "products");

        // 5. find (정렬 + skip + limit)
        List<ProductDocument> documents = mongoTemplate.find(
                new Query(criteria).with(remappedPageable),
                ProductDocument.class,
                "products"
        );

        // 6. ProductSummary 매핑
        List<ProductDto.ProductSummary> items = documents.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        // 7. 카테고리 Detail 매핑
        CategoryDto.Detail categoryDetail = toCategoryDetail(categoryDocument);

        // 8. 페이징 정보
        int totalPages = pageable.getPageSize() > 0
                ? (int) Math.ceil((double) totalItems / pageable.getPageSize())
                : 0;
        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(pageable.getPageNumber() + 1)
                .perPage(items.size())
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(items)
                .pagination(paginationInfo)
                .build();
    }

    // request sort 필드를 MongoDB 필드 경로로 매핑 (createdAt/price/name만 허용, 그 외 IllegalArgumentException)
    private Sort toMongoSort(Sort sort) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            String mongoField;
            switch (order.getProperty()) {
                case "createdAt" -> mongoField = "createdAt";
                case "price" -> mongoField = "price.basePrice";
                case "name" -> mongoField = "name";
                default -> throw new IllegalArgumentException("정렬 불가 필드: " + order.getProperty());
            }
            orders.add(new Sort.Order(order.getDirection(), mongoField));
        }
        return Sort.by(orders);
    }

    // CategoryDocument → CategoryDto.Detail 매핑
    private CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
        CategoryDto.ParentCategory parent = null;
        if (document.getParent() != null) {
            parent = CategoryDto.ParentCategory.builder()
                    .id(document.getParent().getId())
                    .name(document.getParent().getName())
                    .slug(document.getParent().getSlug())
                    .build();
        }

        return CategoryDto.Detail.builder()
                .id(document.getId())
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .parent(parent)
                .build();
    }
}
