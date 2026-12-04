package com.example.ecommerce.service.query.nosql;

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
import com.example.ecommerce.service.query.nosql.service.CategoryNoSqlQueryService;
import com.example.ecommerce.service.query.nosql.service.ProductSearchOperations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryNoSqlQueryServiceTest {

    @Mock
    private CategoryDocumentRepository categoryDocumentRepository;
    @Mock
    private ProductSearchOperations productSearchOperations;
    @Mock
    private CategoryNoSqlMapper categoryNoSqlMapper;
    @Mock
    private ProductNoSqlMapper productNoSqlMapper;

    @Captor
    private ArgumentCaptor<List<Long>> categoryIdsCaptor;
    @Captor
    private ArgumentCaptor<Pageable> pageableCaptor;

    private CategoryNoSqlQueryService service;

    @BeforeEach
    void setUp() {
        service = new CategoryNoSqlQueryService(
                categoryDocumentRepository,
                productSearchOperations,
                categoryNoSqlMapper,
                productNoSqlMapper
        );
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private CategoryDocument category(Long id, Long parentId) {
        CategoryDocument.CategoryDocumentBuilder builder = CategoryDocument.builder()
                .id(id)
                .name("Category-" + id)
                .level(1);
        if (parentId != null) {
            builder.parent(CategoryDocument.ParentCategory.builder()
                    .id(parentId)
                    .name("Category-" + parentId)
                    .build());
        }
        return builder.build();
    }

    private CategoryQuery.CategoryProducts query(Long categoryId, boolean includeSubcategories, String sort) {
        return CategoryQuery.CategoryProducts.builder()
                .categoryId(categoryId)
                .includeSubCategories(includeSubcategories)
                .request(PaginationDto.PaginationRequest.builder()
                        .page(1)
                        .size(10)
                        .sort(sort)
                        .build())
                .build();
    }

    private void stubProductPage() {
        ProductDocument doc1 = ProductDocument.builder().id(10L).name("P10").build();
        ProductDto.ProductSummary summary1 = ProductDto.ProductSummary.builder().id(10L).name("P10").build();
        Page<ProductDocument> page = new PageImpl<>(List.of(doc1), PageRequest.of(0, 10), 1);

        when(productSearchOperations.findProductsByCategoryIds(anyList(), any())).thenReturn(page);
        when(productNoSqlMapper.toProductSummaryDto(doc1)).thenReturn(summary1);
    }

    // -------------------------------------------------------------------------
    // Tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("존재하지 않는 카테고리: 404 ResourceNotFoundException")
    void getCategoryProducts_존재하지_않는_카테고리() {
        when(categoryDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCategoryProducts(query(999L, true, "created_at:desc")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("includeSubcategories=false: 자기 카테고리 ID만으로 상품 조회")
    void getCategoryProducts_하위_카테고리_미포함() {
        CategoryDocument cat2 = category(2L, 1L);
        CategoryDto.Detail detail = CategoryDto.Detail.builder().id(2L).name("Category-2").build();

        when(categoryDocumentRepository.findById(2L)).thenReturn(Optional.of(cat2));
        when(categoryNoSqlMapper.toCategoryDetailDto(cat2)).thenReturn(detail);
        stubProductPage();

        ProductResponse.CategoryProducts response = service.getCategoryProducts(query(2L, false, "created_at:desc"));

        verify(productSearchOperations).findProductsByCategoryIds(categoryIdsCaptor.capture(), pageableCaptor.capture());
        assertThat(categoryIdsCaptor.getValue()).containsExactly(2L);
        assertThat(response.getCategory()).isSameAs(detail);
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getPagination().getCurrentPage()).isEqualTo(1);
        assertThat(response.getPagination().getPerPage()).isEqualTo(10);
    }

    @Test
    @DisplayName("includeSubcategories=true: BFS로 자기 포함 전체 서브트리 ID 수집")
    void getCategoryProducts_전체_서브트리_수집() {
        // 트리 구조:
        //   1
        //  / \
        // 2   3
        // |
        // 4
        // |
        // 5
        CategoryDocument cat1 = category(1L, null);
        CategoryDocument cat2 = category(2L, 1L);
        CategoryDocument cat3 = category(3L, 1L);
        CategoryDocument cat4 = category(4L, 2L);
        CategoryDocument cat5 = category(5L, 4L);

        CategoryDto.Detail detail = CategoryDto.Detail.builder().id(2L).name("Category-2").build();

        when(categoryDocumentRepository.findById(2L)).thenReturn(Optional.of(cat2));
        when(categoryDocumentRepository.findAll()).thenReturn(List.of(cat1, cat2, cat3, cat4, cat5));
        when(categoryNoSqlMapper.toCategoryDetailDto(cat2)).thenReturn(detail);
        stubProductPage();

        service.getCategoryProducts(query(2L, true, "created_at:desc"));

        verify(productSearchOperations).findProductsByCategoryIds(categoryIdsCaptor.capture(), any());
        // 2의 서브트리: 2 → 4 → 5 (3은 1의 자식이므로 제외)
        assertThat(categoryIdsCaptor.getValue()).containsExactly(2L, 4L, 5L);
    }

    private void stubCategoryFound(Long categoryId) {
        CategoryDocument cat = category(categoryId, 1L);
        when(categoryDocumentRepository.findById(categoryId)).thenReturn(Optional.of(cat));
        when(categoryNoSqlMapper.toCategoryDetailDto(cat)).thenReturn(
                CategoryDto.Detail.builder().id(categoryId).name("Category-" + categoryId).build());
        stubProductPage();
    }

    @Test
    @DisplayName("정렬 매핑: created_at:desc → createdAt DESC")
    void getCategoryProducts_정렬_매핑_createdAt() {
        stubCategoryFound(2L);

        service.getCategoryProducts(query(2L, false, "created_at:desc"));

        verify(productSearchOperations).findProductsByCategoryIds(anyList(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort()).containsExactly(Sort.Order.desc("createdAt"));
    }

    @Test
    @DisplayName("정렬 매핑: price:asc → price.basePrice ASC")
    void getCategoryProducts_정렬_매핑_price() {
        stubCategoryFound(2L);

        service.getCategoryProducts(query(2L, false, "price:asc"));

        verify(productSearchOperations).findProductsByCategoryIds(anyList(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort()).containsExactly(Sort.Order.asc("price.basePrice"));
    }

    @Test
    @DisplayName("정렬 매핑: name:desc → name DESC")
    void getCategoryProducts_정렬_매핑_name() {
        stubCategoryFound(2L);

        service.getCategoryProducts(query(2L, false, "name:desc"));

        verify(productSearchOperations).findProductsByCategoryIds(anyList(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort()).containsExactly(Sort.Order.desc("name"));
    }

    @Test
    @DisplayName("정렬 매핑: 허용되지 않은 필드 → IllegalArgumentException")
    void getCategoryProducts_정렬_허용_필드_아님() {
        CategoryDocument cat2 = category(2L, 1L);
        when(categoryDocumentRepository.findById(2L)).thenReturn(Optional.of(cat2));

        assertThatThrownBy(() -> service.getCategoryProducts(query(2L, false, "status:desc")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("status");
    }
}