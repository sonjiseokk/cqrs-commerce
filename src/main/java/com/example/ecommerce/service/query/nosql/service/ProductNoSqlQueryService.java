package com.example.ecommerce.service.query.nosql.service;


import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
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
        Query query = new Query(Criteria.where("status").ne("DELETED"))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "id")))
                .limit(5);

        return mongoTemplate.find(query, ProductDocument.class).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    @Override
    public List<ProductDto.ProductSummary> getPopularProducts() {
        Query query = new Query(Criteria.where("status").ne("DELETED")
                        .andOperator(Criteria.where("rating.count").exists(true)))
                .with(Sort.by(Sort.Direction.DESC, "rating.count"))
                .limit(5);

        return mongoTemplate.find(query, ProductDocument.class).stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();
    }

    public ProductResponse.CategoryProducts getCategoryProducts(Long categoryId, boolean includeSubCategories, PaginationDto.PaginationRequest request) {
        // 카테고리 존재 확인
        CategoryDocument category = categoryDocumentRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("category", categoryId));

        // 카테고리 ID 수집 (자기 자신 + 서브 카테고리, Set으로 중복 제거)
        Set<Long> categoryIds = new LinkedHashSet<>();
        categoryIds.add(category.getId());

        if (includeSubCategories) {
            // children[] 에 포함된 서브 카테고리 ID (CDC 지연으로 stale할 수 있어 findByParentId로 보완)
            if (category.getChildren() != null) {
                category.getChildren().stream()
                        .map(CategoryDocument.ChildCategory::getId)
                        .filter(Objects::nonNull)
                        .forEach(categoryIds::add);
            }
            // parent.id 기준 조회로 보완
            categoryDocumentRepository.findByParentId(categoryId).stream()
                    .map(CategoryDocument::getId)
                    .filter(Objects::nonNull)
                    .forEach(categoryIds::add);
        }

        // 상품 조회 (삭제 제외, createdAt 내림차순 정렬)
        Query query = new Query(Criteria.where("categories.id").in(categoryIds)
                .andOperator(Criteria.where("status").ne("DELETED")));
        query.with(Sort.by(Sort.Direction.DESC, "createdAt"));

        Pageable pageable = request.toPageable();
        long totalItems = mongoTemplate.count(query, ProductDocument.class);
        List<ProductDocument> productDocuments = mongoTemplate.find(query.skip(pageable.getOffset()).limit(pageable.getPageSize()), ProductDocument.class);

        List<ProductDto.ProductSummary> productSummaries = productDocuments.stream()
                .map(productNoSqlMapper::toProductSummaryDto)
                .toList();

        int perPage = pageable.getPageSize();
        int totalPages = perPage > 0 ? (int) Math.ceil((double) totalItems / perPage) : 0;

        PaginationDto.PaginationInfo paginationInfo = PaginationDto.PaginationInfo.builder()
                .totalItems((int) totalItems)
                .totalPages(totalPages)
                .currentPage(pageable.getPageNumber() + 1)
                .perPage(perPage)
                .build();

        // 카테고리 Detail 조립
        CategoryDto.Detail categoryDetail = CategoryDto.Detail.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .level(category.getLevel())
                .imageUrl(category.getImageUrl())
                .parent(category.getParent() != null
                        ? CategoryDto.ParentCategory.builder()
                            .id(category.getParent().getId())
                            .name(category.getParent().getName())
                            .slug(category.getParent().getSlug())
                            .build()
                        : null)
                .build();

        return ProductResponse.CategoryProducts.builder()
                .category(categoryDetail)
                .items(productSummaries)
                .pagination(paginationInfo)
                .build();
    }
}
