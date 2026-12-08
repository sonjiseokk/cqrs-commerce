package com.example.ecommerce.service.query.discovery;

import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ProductDiscoveryNoSqlService}.
 *
 * <p>Pure Mockito unit tests: no Spring context, no embedded MongoDB.
 * {@link MongoTemplate} and {@link CategoryDocumentRepository} are mocked;
 * {@link ProductNoSqlMapper} is a dependency-free concrete class, so a real
 * instance is used to verify the document-to-DTO mapping end to end.
 *
 * <p>Query/Criteria assertions rely only on public Spring Data MongoDB APIs:
 * {@code Query#getSortObject()}, {@code Query#getLimit()} and
 * {@code Query#getQueryObject()} (org.bson.Document).
 */
@ExtendWith(MockitoExtension.class)
class ProductDiscoveryNoSqlServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private CategoryDocumentRepository categoryDocumentRepository;

    /** Real mapper: ProductNoSqlMapper has no injected dependencies. */
    private final ProductNoSqlMapper productNoSqlMapper = new ProductNoSqlMapper();

    private ProductDiscoveryNoSqlService service;

    @BeforeEach
    void setUp() {
        service = new ProductDiscoveryNoSqlService(
                mongoTemplate, productNoSqlMapper, categoryDocumentRepository);
    }

    // ------------------------------------------------------------------
    // Happy path: popular products
    // ------------------------------------------------------------------

    @Test
    void getPopularProducts_queriesRatedNonDeletedProducts_sortedByRatingCountDesc_withLimit5() {
        List<ProductDocument> docs = List.of(
                sampleProduct(1L, "Product A"),
                sampleProduct(2L, "Product B"));
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(docs);

        List<ProductDto.ProductSummary> result =
                service.getPopularProducts(new ProductDiscoveryQuery.GetPopularProducts());

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class));
        Query captured = queryCaptor.getValue();

        // limit is fixed to DISCOVERY_LIMIT (5)
        assertThat(captured.getLimit()).isEqualTo(ProductDiscoveryQuery.DISCOVERY_LIMIT);
        assertThat(captured.getLimit()).isEqualTo(5);

        // tie-breaker sort: rating.count desc -> rating.average desc -> id desc
        assertThat(captured.getSortObject()).isEqualTo(
                new Document()
                        .append("rating.count", -1)
                        .append("rating.average", -1)
                        .append("id", -1));

        // criteria: status ne DELETED AND rating.count gt 0 (products without reviews excluded)
        Document criteria = captured.getQueryObject();
        assertThat(criteria.keySet()).containsExactlyInAnyOrder("status", "rating.count");
        assertThat(((Document) criteria.get("status")).get("$ne")).isEqualTo("DELETED");
        assertThat(((Document) criteria.get("rating.count")).get("$gt")).isEqualTo(0);

        // mapping through the real ProductNoSqlMapper
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(1L);
        assertThat(result.get(0).getName()).isEqualTo("Product A");
        assertThat(result.get(0).getRating()).isEqualTo(4.5);
        assertThat(result.get(0).getReviewCount()).isEqualTo(10);
        assertThat(result.get(0).isInStock()).isTrue();
    }

    // ------------------------------------------------------------------
    // Happy path: new products
    // ------------------------------------------------------------------

    @Test
    void getNewProducts_queriesNonDeletedProducts_sortedByCreatedAtDesc_withLimit5() {
        List<ProductDocument> docs = List.of(sampleProduct(3L, "Product C"));
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(docs);

        List<ProductDto.ProductSummary> result =
                service.getNewProducts(new ProductDiscoveryQuery.GetNewProducts());

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(ProductDocument.class));
        Query captured = queryCaptor.getValue();

        assertThat(captured.getLimit()).isEqualTo(ProductDiscoveryQuery.DISCOVERY_LIMIT);
        assertThat(captured.getLimit()).isEqualTo(5);

        // tie-breaker sort: createdAt desc -> id desc
        assertThat(captured.getSortObject()).isEqualTo(
                new Document()
                        .append("createdAt", -1)
                        .append("id", -1));

        // criteria: only status ne DELETED (no rating filter for "new" list)
        Document criteria = captured.getQueryObject();
        assertThat(criteria.keySet()).containsExactly("status");
        assertThat(((Document) criteria.get("status")).get("$ne")).isEqualTo("DELETED");
        assertThat(criteria).doesNotContainKey("rating.count");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(3L);
    }

    // ------------------------------------------------------------------
    // Happy path: category products (default sort = createdAt)
    // ------------------------------------------------------------------

    @Test
    void getCategoryProducts_filtersByCategoryIds_whitelistSort_zeroBasedPaging() {
        CategoryDocument root = CategoryDocument.builder().id(1L).name("Root").build();
        CategoryDocument child = CategoryDocument.builder().id(2L).name("Child").build();
        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(root));
        when(categoryDocumentRepository.findByParentId(1L)).thenReturn(List.of(child));

        Page<ProductDocument> docPage = new PageImpl<>(
                List.of(sampleProduct(100L, "Category Product")), PageRequest.of(0, 10), 1);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), any(Pageable.class)))
                .thenReturn(docPage);

        ProductDiscoveryQuery.GetCategoryProducts query =
                new ProductDiscoveryQuery.GetCategoryProducts(1L, true, 0, 10, "createdAt");
        Page<ProductDto.ProductSummary> result = service.getCategoryProducts(query);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(mongoTemplate).find(
                queryCaptor.capture(), eq(ProductDocument.class), pageableCaptor.capture());

        // criteria: status ne DELETED AND categories.id in {self, direct children}
        Document criteria = queryCaptor.getValue().getQueryObject();
        assertThat(((Document) criteria.get("status")).get("$ne")).isEqualTo("DELETED");
        Collection<?> inValues =
                (Collection<?>) ((Document) criteria.get("categories.id")).get("$in");
        assertThat(inValues).containsExactlyInAnyOrder(1L, 2L);

        // The service carries the sort on the Pageable only (not on the Query):
        // whitelist sort createdAt (documentPath) desc + id desc tie-breaker
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(
                Sort.Order.by("createdAt").with(Sort.Direction.DESC),
                Sort.Order.desc("id")));

        // page metadata preserved through Page.map
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(100L);
        assertThat(result.getContent().get(0).getReviewCount()).isEqualTo(10);
    }

    @Test
    void getCategoryProducts_withoutSubcategories_filtersOnlyBySelfCategoryId() {
        CategoryDocument root = CategoryDocument.builder().id(1L).name("Root").build();
        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(root));

        Page<ProductDocument> docPage = new PageImpl<>(
                List.of(), PageRequest.of(0, 10), 0);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), any(Pageable.class)))
                .thenReturn(docPage);

        ProductDiscoveryQuery.GetCategoryProducts query =
                new ProductDiscoveryQuery.GetCategoryProducts(1L, false, 0, 10, "createdAt");
        service.getCategoryProducts(query);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(
                queryCaptor.capture(), eq(ProductDocument.class), any(Pageable.class));

        Collection<?> inValues = (Collection<?>)
                ((Document) queryCaptor.getValue().getQueryObject().get("categories.id")).get("$in");
        assertThat(inValues).containsExactly(1L);

        // findByParentId must not be called when includeSubcategories is false
        verify(categoryDocumentRepository, never()).findByParentId(anyLong());
    }

    @Test
    void getCategoryProducts_priceSort_usesDocumentPathPriceBasePriceDesc() {
        CategoryDocument root = CategoryDocument.builder().id(1L).name("Root").build();
        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(root));
        when(categoryDocumentRepository.findByParentId(1L)).thenReturn(List.of());

        Page<ProductDocument> docPage = new PageImpl<>(
                List.of(), PageRequest.of(0, 10), 0);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class), any(Pageable.class)))
                .thenReturn(docPage);

        ProductDiscoveryQuery.GetCategoryProducts query =
                new ProductDiscoveryQuery.GetCategoryProducts(1L, true, 0, 10, "price");
        service.getCategoryProducts(query);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(mongoTemplate).find(
                any(Query.class), eq(ProductDocument.class), pageableCaptor.capture());

        // "price" maps to documentPath "price.basePrice" with DESC direction + id tie-breaker
        // (carried on the Pageable, not on the Query)
        assertThat(pageableCaptor.getValue().getSort()).isEqualTo(Sort.by(
                Sort.Order.by("price.basePrice").with(Sort.Direction.DESC),
                Sort.Order.desc("id")));
    }

    // ------------------------------------------------------------------
    // Boundary: category not found -> empty page, no Mongo query issued
    // ------------------------------------------------------------------

    @Test
    void getCategoryProducts_categoryNotFound_returnsEmptyPageWithoutMongoQuery() {
        when(categoryDocumentRepository.findById(99L)).thenReturn(Optional.empty());

        ProductDiscoveryQuery.GetCategoryProducts query =
                new ProductDiscoveryQuery.GetCategoryProducts(99L, true, 2, 10, "createdAt");
        Page<ProductDto.ProductSummary> result = service.getCategoryProducts(query);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getPageable().getPageNumber()).isEqualTo(2);
        assertThat(result.getPageable().getPageSize()).isEqualTo(10);

        verifyNoInteractions(mongoTemplate);
        verify(categoryDocumentRepository, never()).findByParentId(anyLong());
    }

    // ------------------------------------------------------------------
    // Boundary: sort whitelist violation
    // NOTE: the exception is raised while constructing the GetCategoryProducts
    // record (compact constructor -> SortField.resolveOrDefault -> fromKey),
    // i.e. BEFORE the service method is ever invoked.
    // ------------------------------------------------------------------

    @Test
    void getCategoryProducts_invalidSortKey_throwsIllegalArgumentException_atQueryConstruction() {
        assertThatThrownBy(() ->
                new ProductDiscoveryQuery.GetCategoryProducts(1L, true, 0, 10, "invalidKey"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("invalidKey");

        verifyNoInteractions(mongoTemplate, categoryDocumentRepository);
    }

    @Test
    void getCategoryProducts_nullOrBlankSort_normalizesToCreatedAt_key() {
        assertThat(new ProductDiscoveryQuery.GetCategoryProducts(1L, true, 0, 10, null).sort())
                .isEqualTo("createdAt");
        assertThat(new ProductDiscoveryQuery.GetCategoryProducts(1L, true, 0, 10, "   ").sort())
                .isEqualTo("createdAt");
        // surrounding whitespace is trimmed before whitelist lookup
        assertThat(new ProductDiscoveryQuery.GetCategoryProducts(1L, true, 0, 10, " price ").sort())
                .isEqualTo("price");
    }

    // ------------------------------------------------------------------
    // Fixture helper
    // ------------------------------------------------------------------

    private ProductDocument sampleProduct(long id, String name) {
        return ProductDocument.builder()
                .id(id)
                .name(name)
                .status("ACTIVE")
                .rating(ProductDocument.RatingSummary.builder()
                        .average(4.5)
                        .count(10)
                        .build())
                .build();
    }
}