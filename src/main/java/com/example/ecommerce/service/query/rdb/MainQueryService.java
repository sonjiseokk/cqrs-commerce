package com.example.ecommerce.service.query.rdb;

import com.example.ecommerce.controller.dto.ProductResponse;
import com.example.ecommerce.repository.CategoryQueryRepository;
import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.dto.ProductDto;
import com.example.ecommerce.service.query.nosql.service.ProductNoSqlQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class MainQueryService {
    private final ProductNoSqlQueryService productNoSqlQueryService;
    private final CategoryQueryRepository categoryQueryRepository;

    @Transactional(readOnly = true)
    public ProductResponse.MainPage main() {
        List<ProductDto.ProductSummary> newProducts = productNoSqlQueryService.getNewProducts();

        List<ProductDto.ProductSummary> popularProducts = productNoSqlQueryService.getPopularProducts();

        List<CategoryDto.FeaturedCategory> featuredCategories = categoryQueryRepository.getFeaturedCategories();

        return ProductResponse.MainPage.builder()
                .newProducts(newProducts)
                .popularProducts(popularProducts)
                .featuredCategories(featuredCategories)
                .build();
    }
}
