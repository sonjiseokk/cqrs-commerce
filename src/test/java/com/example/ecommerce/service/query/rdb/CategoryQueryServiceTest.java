package com.example.ecommerce.service.query.rdb;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.repository.CategoryRepository;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.mapper.CategoryMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryQueryServiceTest {

    @Mock private CategoryRepository categoryRepository;
    @Mock private CategoryMapper categoryMapper;
    @Mock private ProductNoSqlQueryService productNoSqlQueryService;

    @InjectMocks
    private CategoryQueryService service;

    @Test
    void categoryProductsUseMongoForParentAndAllNestedSubcategories() {
        Category parent = category(1L, 1, null);
        Category child = category(2L, 2, parent);
        Category grandchild = category(3L, 3, child);
        PaginationDto.PaginationRequest pagination = PaginationDto.PaginationRequest.builder().page(1).size(10).build();
        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(1L)
                .includeSubCategories(true)
                .request(pagination)
                .build();
        CategoryDto.Detail detail = CategoryDto.Detail.builder().id(1L).build();
        ProductResponse.GetProductList mongoResponse = ProductResponse.GetProductList.builder()
                .items(List.of())
                .pagination(PaginationDto.PaginationInfo.builder().totalItems(0).totalPages(0).currentPage(1).perPage(10).build())
                .build();

        when(categoryRepository.findByIdWithParent(1L)).thenReturn(Optional.of(parent));
        when(categoryRepository.findAll()).thenReturn(List.of(parent, child, grandchild));
        when(categoryMapper.toCategoryDetail(parent)).thenReturn(detail);
        when(productNoSqlQueryService.getProductsByCategoryIds(any(), eq(pagination))).thenReturn(mongoResponse);

        ProductResponse.CategoryProducts result = service.getCategoryProducts(query);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> captor = ArgumentCaptor.forClass(List.class);
        verify(productNoSqlQueryService).getProductsByCategoryIds(captor.capture(), eq(pagination));
        assertThat(captor.getValue()).containsExactly(1L, 2L, 3L);
        assertThat(result.getCategory()).isSameAs(detail);
        assertThat(result.getPagination()).isSameAs(mongoResponse.getPagination());
    }

    private Category category(Long id, int level, Category parent) {
        return Category.builder()
                .id(id)
                .name("category-" + id)
                .slug("category-" + id)
                .level(level)
                .parent(parent)
                .build();
    }
}
