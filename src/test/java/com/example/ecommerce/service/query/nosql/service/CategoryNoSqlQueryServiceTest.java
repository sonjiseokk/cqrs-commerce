package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryNoSqlQueryServiceTest {
    @Mock
    private CategoryDocumentRepository categoryDocumentRepository;
    @Mock
    private ProductSearchOperations productSearchOperations;
    @Mock
    private ProductNoSqlMapper productNoSqlMapper;
    @InjectMocks
    private CategoryNoSqlQueryService categoryNoSqlQueryService;

    @Test
    @DisplayName("하위 카테고리를 재귀적으로 포함해 MongoDB 상품을 조회한다")
    void shouldReturnProductsIncludingDescendantCategories() {
        CategoryDocument root = category(1L, null);
        CategoryDocument child = category(2L, 1L);
        CategoryDocument grandchild = category(3L, 2L);
        ProductDocument product = ProductDocument.builder().id(10L).build();
        ProductDto.ProductSummary summary = ProductDto.ProductSummary.builder().id(10L).build();
        CategoryQuery.CategoryProducts query = categoryQuery(PageRequest.of(0, 10), true);
        org.springframework.data.domain.Pageable pageable = query.getRequest().toPageable();

        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(root));
        when(categoryDocumentRepository.findAll()).thenReturn(List.of(root, child, grandchild));
        when(productSearchOperations.findProductsByCategoryIds(eq(List.of(1L, 2L, 3L)), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(product), pageable, 1));
        when(productNoSqlMapper.toProductSummaryDto(product)).thenReturn(summary);

        ProductResponse.CategoryProducts result = categoryNoSqlQueryService.getCategoryProducts(query);

        assertThat(result.getItems()).containsExactly(summary);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(1);
        assertThat(result.getCategory().getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("카테고리가 없으면 상품 조회 없이 예외를 던진다")
    void shouldThrowWhenCategoryDoesNotExist() {
        CategoryQuery.CategoryProducts query = categoryQuery(PageRequest.of(0, 10), true);
        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryNoSqlQueryService.getCategoryProducts(query))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(productSearchOperations, never()).findProductsByCategoryIds(
                org.mockito.ArgumentMatchers.anyList(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("하위 카테고리 제외 시 요청한 카테고리 상품만 조회한다")
    void shouldReturnProductsFromRequestedCategoryOnly() {
        CategoryDocument root = category(1L, null);
        CategoryQuery.CategoryProducts query = categoryQuery(PageRequest.of(0, 10), false);
        org.springframework.data.domain.Pageable pageable = query.getRequest().toPageable();
        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(root));
        when(productSearchOperations.findProductsByCategoryIds(List.of(1L), pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        ProductResponse.CategoryProducts result = categoryNoSqlQueryService.getCategoryProducts(query);

        assertThat(result.getItems()).isEmpty();
        verify(categoryDocumentRepository, never()).findAll();
        verify(productSearchOperations).findProductsByCategoryIds(List.of(1L), pageable);
    }

    private CategoryQuery.CategoryProducts categoryQuery(PageRequest pageable, boolean includeSubcategories) {
        PaginationDto.PaginationRequest pagination = PaginationDto.PaginationRequest.builder()
                .page(pageable.getPageNumber() + 1)
                .size(pageable.getPageSize())
                .sort("created_at:desc")
                .build();
        return CategoryQuery.CategoryProducts.builder()
                .categoryId(1L)
                .includeSubCategories(includeSubcategories)
                .request(pagination)
                .build();
    }

    private CategoryDocument category(Long id, Long parentId) {
        CategoryDocument.ParentCategory parent = parentId == null ? null
                : CategoryDocument.ParentCategory.builder().id(parentId).build();
        return CategoryDocument.builder()
                .id(id)
                .name("category-" + id)
                .slug("category-" + id)
                .level(id.intValue())
                .parent(parent)
                .build();
    }
}
