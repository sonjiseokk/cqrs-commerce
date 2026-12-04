package com.example.ecommerce.controller.mapper;

import com.example.ecommerce.controller.dto.*;
import com.example.ecommerce.service.command.ProductCommand;
import com.example.ecommerce.service.dto.PaginationDto;
import com.example.ecommerce.service.query.ProductQuery;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface ProductRequestMapper {
    ProductCommand.CreateProduct toCreateCommand(ProductRequest.Product request);

    @Mapping(target = "pagination", source = "request", qualifiedByName = "toPagination")
    ProductQuery.ListProducts toListQueryCommand(ProductRequest.ListRequest request);

    @Named("toPagination")
    default PaginationDto.PaginationRequest toPaginationInfo(ProductRequest.ListRequest request) {
        return PaginationDto.PaginationRequest.builder()
                .page(request.getPage())
                .size(request.getPerPage())
                .sort(request.getSort())
                .build();
    }

    ProductQuery.GetProduct toGetProductCommand(Long productId);

    ProductCommand.UpdateProduct toUpdateCommand(ProductRequest.Product request, Long productId);

    ProductCommand.DeleteProduct toDeleteProductCommand(Long productId);

    ProductCommand.UpdateOption toUpdateOptionCommand(ProductRequest.OptionDto request, Long productId, Long optionId);

    ProductCommand.DeleteOption toDeleteOptionCommand(Long productId, Long optionId);

    ProductCommand.CreateImage toCreateImageCommand(ProductRequest.ImageDto request, Long productId);

    ProductCommand.DeleteImage toDeleteImageCommand(Long productId, Long imageId);

    default ProductQuery.GetPopularProducts toGetPopularProductsQuery(Integer limit) {
        return ProductQuery.GetPopularProducts.builder()
                .limit(limit != null ? limit : 5)
                .build();
    }

    default ProductQuery.GetLatestProducts toGetLatestProductsQuery(Integer limit) {
        return ProductQuery.GetLatestProducts.builder()
                .limit(limit != null ? limit : 5)
                .build();
    }

    default ProductQuery.GetCategoryProducts toGetCategoryProductsQuery(ProductRequest.CategoryRequest request) {
        return ProductQuery.GetCategoryProducts.builder()
                .categoryId(request.getCategoryId())
                .includeSubCategories(request.isIncludeSubCategories())
                .pagination(PaginationDto.PaginationRequest.builder()
                        .page(request.getPage())
                        .size(request.getSize())
                        .sort(request.getSort())
                        .build())
                .build();
    }
}

