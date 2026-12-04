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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
    private CategoryNoSqlQueryService service;

    @Test
    @DisplayName("하위 카테고리를 포함해 MongoDB 상품을 페이지 조회한다")
    void getCategoryProducts_includesAllDescendantCategories() {
        CategoryDocument root = category(1L, null);
        CategoryDocument child = category(2L, 1L);
        CategoryDocument grandchild = category(3L, 2L);
        ProductDocument product = ProductDocument.builder().id(10L).build();
        ProductDto.ProductSummary summary = ProductDto.ProductSummary.builder().id(10L).build();
        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(1L)
                .includeSubCategories(true)
                .request(PaginationDto.PaginationRequest.builder().page(1).size(10).build())
                .build();
        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(root));
        when(categoryDocumentRepository.findAll()).thenReturn(List.of(root, child, grandchild));
        when(productSearchOperations.findProductsByCategoryIds(any(), any()))
                .thenReturn(new PageImpl<>(List.of(product), PageRequest.of(0, 10), 1));
        when(productNoSqlMapper.toProductSummaryDto(product)).thenReturn(summary);

        ProductResponse.CategoryProducts result = service.getCategoryProducts(query);

        ArgumentCaptor<List<Long>> categoryIds = ArgumentCaptor.forClass(List.class);
        org.mockito.Mockito.verify(productSearchOperations)
                .findProductsByCategoryIds(categoryIds.capture(), any(Pageable.class));
        assertThat(categoryIds.getValue()).containsExactly(1L, 2L, 3L);
        assertThat(result.getItems()).containsExactly(summary);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(1);
        assertThat(result.getCategory().getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("존재하지 않는 카테고리를 조회하면 예외가 발생한다")
    void getCategoryProducts_throwsWhenCategoryDoesNotExist() {
        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(99L)
                .request(PaginationDto.PaginationRequest.builder().build())
                .build();
        when(categoryDocumentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCategoryProducts(query))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    private CategoryDocument category(Long id, Long parentId) {
        CategoryDocument.ParentCategory parent = parentId == null ? null
                : CategoryDocument.ParentCategory.builder().id(parentId).build();
        return CategoryDocument.builder()
                .id(id)
                .name("category-" + id)
                .level(id.intValue())
                .parent(parent)
                .build();
    }
}
