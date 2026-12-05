package com.example.ecommerce.service.mapper;

import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.WARN)
public interface CategoryNoSqlMapper {

    CategoryDto.Detail toCategoryDetail(CategoryDocument categoryDocument);

    CategoryDto.ParentCategory toParentCategory(CategoryDocument.ParentCategory parentCategory);
}
