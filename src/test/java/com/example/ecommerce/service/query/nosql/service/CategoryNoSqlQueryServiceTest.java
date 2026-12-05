package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.ResourceNotFoundException;
import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.CategoryDto;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CategoryNoSqlQueryService 단위 테스트")
class CategoryNoSqlQueryServiceTest {

    @Mock
    private CategoryDocumentRepository categoryDocumentRepository;

    @Mock
    private ProductSearchOperations productSearchOperations;

    @Mock
    private ProductNoSqlMapper productNoSqlMapper;

    @InjectMocks
    private CategoryNoSqlQueryService categoryNoSqlQueryService;

    private CategoryDocument createCategoryDocument(Long id, String name, Integer level, Long parentId) {
        CategoryDocument.CategoryDocumentBuilder builder = CategoryDocument.builder()
                .id(id)
                .name(name)
                .slug("slug-" + id)
                .level(level);
        if (parentId != null) {
            builder.parent(CategoryDocument.ParentCategory.builder()
                    .id(parentId)
                    .name("부모" + parentId)
                    .slug("slug-" + parentId)
                    .build());
        }
        return builder.build();
    }

    @Test
    @DisplayName("getCategoryProducts - 카테고리가 존재하지 않으면 ResourceNotFoundException 을 던진다")
    void getCategoryProducts_categoryNotFound_throwsException() {
        when(categoryDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryNoSqlQueryService.getCategoryProducts(
                CategoryQuery.CategoryProducts.builder().categoryId(999L).build()))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(productSearchOperations, productNoSqlMapper);
    }

    @Test
    @DisplayName("getCategoryProducts - includeSubCategories 가 false 면 null 을 반환한다")
    void getCategoryProducts_includeSubCategoriesFalse_returnsNull() {
        CategoryDocument categoryDoc = createCategoryDocument(1L, "전자제품", 1, null);
        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(categoryDoc));

        ProductResponse.CategoryProducts result = categoryNoSqlQueryService.getCategoryProducts(
                CategoryQuery.CategoryProducts.builder().categoryId(1L).includeSubCategories(false).build());

        assertThat(result).isNull();
        verifyNoInteractions(productSearchOperations, productNoSqlMapper);
    }

    @Test
    @DisplayName("getCategoryProducts - 자식+부모 카테고리 ID 로 상품을 조회하고 페이징 정보를 구성한다")
    void getCategoryProducts_collectsChildAndParentIds() {
        CategoryDocument.ChildCategory child1 = CategoryDocument.ChildCategory.builder()
                .id(11L).name("노트북").slug("laptop").level(2).build();
        CategoryDocument.ChildCategory child2 = CategoryDocument.ChildCategory.builder()
                .id(12L).name("태블릿").slug("tablet").level(2).build();
        CategoryDocument categoryDoc = createCategoryDocument(1L, "전자제품", 1, null);
        categoryDoc.setChildren(List.of(child1, child2));

        when(categoryDocumentRepository.findById(1L)).thenReturn(Optional.of(categoryDoc));

        ProductDocument productDoc = ProductDocument.builder().id(100L).name("상품").status("ACTIVE").build();
        Page<ProductDocument> productPage = new PageImpl<>(List.of(productDoc), PageRequest.of(1, 10), 25L);
        when(productSearchOperations.searchProductsByCategoryIds(anyList(), any(Pageable.class)))
                .thenReturn(productPage);

        ProductDto.ProductSummary summary = ProductDto.ProductSummary.builder().id(100L).name("상품").build();
        when(productNoSqlMapper.toProductSummaryDto(productDoc)).thenReturn(summary);

        ProductResponse.CategoryProducts result = categoryNoSqlQueryService.getCategoryProducts(
                CategoryQuery.CategoryProducts.builder()
                        .categoryId(1L)
                        .request(PaginationDto.PaginationRequest.builder().page(2).size(10).build())
                        .build());

        // 자식 ID 들 먼저, 부모 ID 마지막 (RDB collectSubCategoryIds 와 동일 순서)
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productSearchOperations).searchProductsByCategoryIds(eq(List.of(11L, 12L, 1L)), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);

        assertThat(result.getCategory().getId()).isEqualTo(1L);
        assertThat(result.getItems()).containsExactly(summary);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(25);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(3);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(1);
        assertThat(result.getPagination().getPerPage()).isEqualTo(10);
    }

    @Test
    @DisplayName("getAllCategories - level 1 루트부터 findByParentId 재귀로 트리를 구성한다")
    void getAllCategories_buildsRecursiveTree() {
        CategoryDocument root = createCategoryDocument(1L, "전자제품", 1, null);
        CategoryDocument child = createCategoryDocument(11L, "노트북", 2, 1L);
        CategoryDocument grandChild = createCategoryDocument(111L, "게이밍 노트북", 3, 11L);

        when(categoryDocumentRepository.findAll()).thenReturn(List.of(root, child, grandChild));
        when(categoryDocumentRepository.findByParentId(1L)).thenReturn(List.of(child));
        when(categoryDocumentRepository.findByParentId(11L)).thenReturn(List.of(grandChild));
        when(categoryDocumentRepository.findByParentId(111L)).thenReturn(List.of());

        List<CategoryDto.Category> result = categoryNoSqlQueryService.getAllCategories(
                CategoryQuery.ListCategory.builder().build());

        assertThat(result).hasSize(1);
        CategoryDto.Category rootDto = result.get(0);
        assertThat(rootDto.getId()).isEqualTo("1");
        assertThat(rootDto.getChildren()).hasSize(1);
        assertThat(rootDto.getChildren().get(0).getId()).isEqualTo("11");
        assertThat(rootDto.getChildren().get(0).getChildren()).hasSize(1);
        assertThat(rootDto.getChildren().get(0).getChildren().get(0).getId()).isEqualTo("111");
        assertThat(rootDto.getChildren().get(0).getChildren().get(0).getChildren()).isEmpty();
    }

    @Test
    @DisplayName("getAllCategories - level 조건 지정 시 해당 레벨만 루트로 트리를 구성한다")
    void getAllCategories_filtersByLevel() {
        CategoryDocument root = createCategoryDocument(1L, "전자제품", 1, null);
        CategoryDocument child = createCategoryDocument(11L, "노트북", 2, 1L);

        when(categoryDocumentRepository.findAll()).thenReturn(List.of(root, child));
        when(categoryDocumentRepository.findByParentId(11L)).thenReturn(List.of());

        List<CategoryDto.Category> result = categoryNoSqlQueryService.getAllCategories(
                CategoryQuery.ListCategory.builder().level(2).build());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo("11");
        assertThat(result.get(0).getChildren()).isEmpty();

        verify(categoryDocumentRepository).findByParentId(11L);
        verify(categoryDocumentRepository, never()).findByParentId(1L);
    }

    @Test
    @DisplayName("getAllCategories - query 가 null 이면 기본 level 1 로 조회한다")
    void getAllCategories_nullQuery_defaultsToLevel1() {
        CategoryDocument root = createCategoryDocument(1L, "전자제품", 1, null);

        when(categoryDocumentRepository.findAll()).thenReturn(List.of(root));
        when(categoryDocumentRepository.findByParentId(1L)).thenReturn(List.of());

        List<CategoryDto.Category> result = categoryNoSqlQueryService.getAllCategories(null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo("1");
        assertThat(result.get(0).getChildren()).isEmpty();
    }
}
