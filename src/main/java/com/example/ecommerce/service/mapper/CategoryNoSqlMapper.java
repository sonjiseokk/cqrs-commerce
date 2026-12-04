package com.example.ecommerce.service.mapper;

import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import org.springframework.stereotype.Component;

@Component
public class CategoryNoSqlMapper {

    /**
     * CategoryDocument를 CategoryDto.Detail로 변환
     */
    public CategoryDto.Detail toCategoryDetailDto(CategoryDocument document) {
        if (document == null) {
            return null;
        }

        CategoryDto.Detail.DetailBuilder builder = CategoryDto.Detail.builder()
                .id(document.getId())
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl());

        if (document.getParent() != null) {
            builder.parent(CategoryDto.ParentCategory.builder()
                    .id(document.getParent().getId())
                    .name(document.getParent().getName())
                    .slug(document.getParent().getSlug())
                    .build());
        }

        return builder.build();
    }
}