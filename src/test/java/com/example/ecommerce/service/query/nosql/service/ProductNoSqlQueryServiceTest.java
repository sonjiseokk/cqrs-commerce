package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.mapper.ProductNoSqlMapper;
import com.example.ecommerce.service.query.nosql.entity.ProductDocument;
import com.example.ecommerce.service.query.nosql.operation.ProductDocumentOperations;
import com.example.ecommerce.service.query.nosql.repository.BrandDocumentRepository;
import com.example.ecommerce.service.query.nosql.repository.SellerDocumentRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductNoSqlQueryServiceTest {

    @Mock private ProductDocumentOperations productDocumentOperations;
    @Mock private SellerDocumentRepository sellerDocumentRepository;
    @Mock private ProductNoSqlMapper productNoSqlMapper;
    @Mock private BrandDocumentRepository brandDocumentRepository;
    @Mock private ProductSearchOperations productSearchOperations;

    @InjectMocks
    private ProductNoSqlQueryService service;

    @Test
    void popularProductsReturnOneBasedPaginationFromNoSqlPage() {
        ProductDocument document = ProductDocument.builder().id(7L).build();
        ProductDto.ProductSummary summary = ProductDto.ProductSummary.builder().id(7L).build();
        when(productSearchOperations.findPopularProducts(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(document), PageRequest.of(1, 2), 5));
        when(productNoSqlMapper.toProductSummaryDto(document)).thenReturn(summary);

        ProductResponse.GetProductList result = service.getPopularProducts(pagination(2, 2));

        assertThat(result.getItems()).containsExactly(summary);
        assertThat(result.getPagination().getCurrentPage()).isEqualTo(2);
        assertThat(result.getPagination().getPerPage()).isEqualTo(2);
        assertThat(result.getPagination().getTotalItems()).isEqualTo(5);
    }

    @Test
    void categoryProductsPassAllCategoryIdsAndConvertedPageToMongoOperations() {
        when(productSearchOperations.findProductsByCategoryIds(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 20), 0));

        service.getProductsByCategoryIds(List.of(1L, 2L, 3L), pagination(3, 20));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> categoryCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productSearchOperations).findProductsByCategoryIds(categoryCaptor.capture(), pageableCaptor.capture());
        assertThat(categoryCaptor.getValue()).containsExactly(1L, 2L, 3L);
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
    }

    private PaginationDto.PaginationRequest pagination(int page, int size) {
        return PaginationDto.PaginationRequest.builder().page(page).size(size).build();
    }
}
