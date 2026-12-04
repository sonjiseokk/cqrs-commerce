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

    default ProductQuery.GetPopularProducts toGetPopularProductsQuery(ProductRequest.SimpleListRequest request) {
        PaginationDto.PaginationRequest pagination = toSimplePagination(request);
        return ProductQuery.GetPopularProducts.builder()
                .pagination(pagination)
                .build();
    }

    default ProductQuery.GetRecentProducts toGetRecentProductsQuery(ProductRequest.SimpleListRequest request) {
        PaginationDto.PaginationRequest pagination = toSimplePagination(request);
        return ProductQuery.GetRecentProducts.builder()
                .pagination(pagination)
                .build();
    }

    default ProductQuery.GetProductsByCategory toGetProductsByCategoryQuery(Long categoryId, ProductRequest.SimpleListRequest request) {
        PaginationDto.PaginationRequest pagination = toSimplePagination(request);
        return ProductQuery.GetProductsByCategory.builder()
                .categoryId(categoryId)
                .pagination(pagination)
                .build();
    }

    default PaginationDto.PaginationRequest toSimplePagination(ProductRequest.SimpleListRequest request) {
        int page = request.getPage() == null ? 1 : request.getPage();
        int size = request.getPerPage() == null ? 10 : request.getPerPage();
        return PaginationDto.PaginationRequest.builder()
                .page(page)
                .size(size)
                .build();
    }

    ProductCommand.UpdateProduct toUpdateCommand(ProductRequest.Product request, Long productId);

    ProductCommand.DeleteProduct toDeleteProductCommand(Long productId);

    ProductCommand.UpdateOption toUpdateOptionCommand(ProductRequest.OptionDto request, Long productId, Long optionId);

    ProductCommand.DeleteOption toDeleteOptionCommand(Long productId, Long optionId);

    ProductCommand.CreateImage toCreateImageCommand(ProductRequest.ImageDto request, Long productId);

    ProductCommand.DeleteImage toDeleteImageCommand(Long productId, Long imageId);
}

