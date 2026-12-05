package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.CategoryNoSqlMapper;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.ProductDocumentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductNoSqlQueryServiceTest {

    @Mock
    private ProductDocumentRepository productDocumentRepository;

    @Mock
    private CategoryDocumentRepository categoryDocumentRepository;

    @Mock
    private ProductNoSqlMapper productNoSqlMapper;

    @Mock
    private CategoryNoSqlMapper categoryNoSqlMapper;

    @InjectMocks
    private ProductNoSqlQueryService productNoSqlQueryService;

    @Captor
    private ArgumentCaptor<Collection<Long>> categoryIdsCaptor;

    @Captor
    private ArgumentCaptor<Pageable> pageableCaptor;

    // -------------------------------------------------------------------------
    // getNewProducts
    // -------------------------------------------------------------------------

    @Test
    void getNewProducts_queriesTop5ExcludingDeletedAndMapsToSummaries() {
        ProductDocument doc1 = productDocument(1L, "product-1");
        ProductDocument doc2 = productDocument(2L, "product-2");
        ProductDto.ProductSummary summary1 = productSummary(1L, "product-1");
        ProductDto.ProductSummary summary2 = productSummary(2L, "product-2");

        when(productDocumentRepository.findTop5ByStatusNotOrderByCreatedAtDescIdDesc("DELETED"))
                .thenReturn(List.of(doc1, doc2));
        when(productNoSqlMapper.toProductSummaryDto(doc1)).thenReturn(summary1);
        when(productNoSqlMapper.toProductSummaryDto(doc2)).thenReturn(summary2);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getNewProducts();

        assertThat(result).containsExactly(summary1, summary2);
        verify(productDocumentRepository).findTop5ByStatusNotOrderByCreatedAtDescIdDesc("DELETED");
    }

    // -------------------------------------------------------------------------
    // getPopularProducts
    // -------------------------------------------------------------------------

    @Test
    void getPopularProducts_queriesTop5WithRatingCountGreaterThanZeroSortedByRatingCountDesc() {
        ProductDocument doc = productDocument(10L, "popular-product");
        ProductDto.ProductSummary summary = productSummary(10L, "popular-product");

        when(productDocumentRepository.findByStatusNotAndRating_CountGreaterThan(anyString(), anyInt(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc)));
        when(productNoSqlMapper.toProductSummaryDto(doc)).thenReturn(summary);

        List<ProductDto.ProductSummary> result = productNoSqlQueryService.getPopularProducts();

        assertThat(result).containsExactly(summary);

        verify(productDocumentRepository)
                .findByStatusNotAndRating_CountGreaterThan(eq("DELETED"), eq(0), pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(5);

        Sort sort = pageable.getSort();
        assertThat(sort.getOrderFor("rating.count")).isNotNull();
        assertThat(sort.getOrderFor("rating.count").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(sort.getOrderFor("id")).isNotNull();
        assertThat(sort.getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    // -------------------------------------------------------------------------
    // getCategoryProducts
    // -------------------------------------------------------------------------

    @Test
    void getCategoryProducts_withSubCategories_queriesTargetAndDirectChildren() {
        CategoryDocument category = categoryDocument(1L, "tops");
        CategoryDocument child1 = categoryDocument(11L, "t-shirts");
        CategoryDocument child2 = categoryDocument(12L, "shirts");
        CategoryDto.Detail categoryDetail = CategoryDto.Detail.builder().id(1L).name("tops").build();

        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(category));
        when(categoryDocumentRepository.findByParentId(1L)).thenReturn(List.of(child1, child2));
        when(categoryNoSqlMapper.toCategoryDetail(category)).thenReturn(categoryDetail);

        ProductDocument doc1 = productDocument(100L, "product-100");
        ProductDocument doc2 = productDocument(101L, "product-101");
        ProductDto.ProductSummary summary1 = productSummary(100L, "product-100");
        ProductDto.ProductSummary summary2 = productSummary(101L, "product-101");
        when(productDocumentRepository.findByCategories_IdInAndStatusNot(anyCollection(), eq("DELETED"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc1, doc2)));
        when(productNoSqlMapper.toProductSummaryDto(doc1)).thenReturn(summary1);
        when(productNoSqlMapper.toProductSummaryDto(doc2)).thenReturn(summary2);

        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(1L)
                .includeSubCategories(true)
                .request(PaginationDto.PaginationRequest.builder()
                        .page(1)
                        .size(10)
                        .sort("created_at:desc")
                        .build())
                .build();

        ProductResponse.CategoryProducts result = productNoSqlQueryService.getCategoryProducts(query);

        verify(categoryDocumentRepository).findByParentId(1L);
        verify(productDocumentRepository)
                .findByCategories_IdInAndStatusNot(categoryIdsCaptor.capture(), eq("DELETED"), pageableCaptor.capture());
        assertThat(categoryIdsCaptor.getValue()).containsExactlyInAnyOrder(1L, 11L, 12L);

        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort().getOrderFor("createdAt")).isNotNull();
        assertThat(pageable.getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);

        assertThat(result.getCategory()).isEqualTo(categoryDetail);
        assertThat(result.getItems()).containsExactly(summary1, summary2);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(2);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(1);
        assertThat(result.getPagination().getCurrentPage()).isZero();
        assertThat(result.getPagination().getPerPage()).isEqualTo(2);
    }

    @Test
    void getCategoryProducts_withoutSubCategories_queriesTargetCategoryOnly() {
        CategoryDocument category = categoryDocument(1L, "tops");
        CategoryDto.Detail categoryDetail = CategoryDto.Detail.builder().id(1L).name("tops").build();

        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(category));
        when(categoryNoSqlMapper.toCategoryDetail(category)).thenReturn(categoryDetail);

        ProductDocument doc = productDocument(100L, "product-100");
        ProductDto.ProductSummary summary = productSummary(100L, "product-100");
        when(productDocumentRepository.findByCategories_IdInAndStatusNot(anyCollection(), eq("DELETED"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc)));
        when(productNoSqlMapper.toProductSummaryDto(doc)).thenReturn(summary);

        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(1L)
                .includeSubCategories(false)
                .request(PaginationDto.PaginationRequest.builder()
                        .page(1)
                        .size(10)
                        .sort("created_at:desc")
                        .build())
                .build();

        ProductResponse.CategoryProducts result = productNoSqlQueryService.getCategoryProducts(query);

        verify(categoryDocumentRepository, never()).findByParentId(1L);
        verify(productDocumentRepository)
                .findByCategories_IdInAndStatusNot(categoryIdsCaptor.capture(), eq("DELETED"), pageableCaptor.capture());
        assertThat(categoryIdsCaptor.getValue()).containsExactly(1L);
        assertThat(result.getCategory()).isEqualTo(categoryDetail);
        assertThat(result.getItems()).containsExactly(summary);
    }

    @Test
    void getCategoryProducts_throwsResourceNotFoundException_whenCategoryDoesNotExist() {
        when(categoryDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(999L)
                .includeSubCategories(true)
                .request(PaginationDto.PaginationRequest.builder()
                        .page(1)
                        .size(10)
                        .sort("created_at:desc")
                        .build())
                .build();

        assertThatThrownBy(() -> productNoSqlQueryService.getCategoryProducts(query))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("category")
                .hasMessageContaining("999");

        verifyNoInteractions(productDocumentRepository);
    }

    @Test
    void getCategoryProducts_mapsPriceSortToPriceBasePriceField() {
        CategoryDocument category = categoryDocument(1L, "tops");
        CategoryDto.Detail categoryDetail = CategoryDto.Detail.builder().id(1L).name("tops").build();

        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(category));
        when(categoryNoSqlMapper.toCategoryDetail(category)).thenReturn(categoryDetail);

        ProductDocument doc = productDocument(100L, "product-100");
        ProductDto.ProductSummary summary = productSummary(100L, "product-100");
        when(productDocumentRepository.findByCategories_IdInAndStatusNot(anyCollection(), eq("DELETED"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc)));
        when(productNoSqlMapper.toProductSummaryDto(doc)).thenReturn(summary);

        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(1L)
                .includeSubCategories(false)
                .request(PaginationDto.PaginationRequest.builder()
                        .page(2)
                        .size(5)
                        .sort("price:asc")
                        .build())
                .build();

        productNoSqlQueryService.getCategoryProducts(query);

        verify(productDocumentRepository)
                .findByCategories_IdInAndStatusNot(anyCollection(), eq("DELETED"), pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(1); // request page 2 -> zero-based index 1
        assertThat(pageable.getPageSize()).isEqualTo(5);

        Sort sort = pageable.getSort();
        assertThat(sort.getOrderFor("price.basePrice")).isNotNull();
        assertThat(sort.getOrderFor("price.basePrice").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(sort.getOrderFor("price")).isNull();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private ProductDocument productDocument(Long id, String name) {
        return ProductDocument.builder()
                .id(id)
                .name(name)
                .status("ACTIVE")
                .build();
    }

    private ProductDto.ProductSummary productSummary(Long id, String name) {
        return ProductDto.ProductSummary.builder()
                .id(id)
                .name(name)
                .build();
    }

    private CategoryDocument categoryDocument(Long id, String name) {
        return CategoryDocument.builder()
                .id(id)
                .name(name)
                .build();
    }
}
