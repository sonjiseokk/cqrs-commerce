package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.CategoryQuery;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.CategoryDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductNoSqlQueryServiceTest {

    @Mock
    private ProductDocumentOperations productDocumentOperations;
    @Mock
    private SellerDocumentRepository sellerDocumentRepository;
    @Mock
    private ProductNoSqlMapper productNoSqlMapper;
    @Mock
    private BrandDocumentRepository brandDocumentRepository;
    @Mock
    private ProductSearchOperations productSearchOperations;
    @Mock
    private CategoryDocumentRepository categoryDocumentRepository;

    @InjectMocks
    private ProductNoSqlQueryService service;

    @Test
    void 카테고리_조회는_요청한_경우_모든_하위_카테고리를_포함한다() {
        // Given
        CategoryDocument root = category(10L, null);
        CategoryDocument child = category(11L, 10L);
        CategoryDocument grandchild = category(12L, 11L);
        PaginationDto.PaginationRequest pagination = PaginationDto.PaginationRequest.builder()
                .page(1)
                .size(10)
                .build();
        CategoryQuery.CategoryProducts query = CategoryQuery.CategoryProducts.builder()
                .categoryId(10L)
                .includeSubCategories(true)
                .request(pagination)
                .build();
        when(categoryDocumentRepository.findById(10L)).thenReturn(Optional.of(root));
        when(categoryDocumentRepository.findAll()).thenReturn(List.of(root, child, grandchild));
        when(productSearchOperations.findByCategoryIds(eq(List.of(10L, 11L, 12L)), any()))
                .thenAnswer(invocation -> new PageImpl<>(List.of(), invocation.getArgument(1), 0));

        // When
        ProductResponse.CategoryProducts response = service.getCategoryProducts(query);

        // Then
        verify(productSearchOperations).findByCategoryIds(eq(List.of(10L, 11L, 12L)), any());
        assertThat(response.getPagination().getPerPage()).isEqualTo(10);
    }

    private CategoryDocument category(Long id, Long parentId) {
        CategoryDocument.ParentCategory parent = parentId == null
                ? null
                : CategoryDocument.ParentCategory.builder().id(parentId).build();
        return CategoryDocument.builder()
                .id(id)
                .name("category-" + id)
                .parent(parent)
                .build();
    }
}
