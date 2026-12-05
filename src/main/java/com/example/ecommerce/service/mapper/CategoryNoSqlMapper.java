package com.example.ecommerce.service.mapper;

import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@Slf4j
public class CategoryNoSqlMapper {

    /**
     * CategoryDocument를 CategoryDto.Category로 변환 (children 임베디드를 트리로 구성)
     * 주의: CategoryDto.Category.id는 String 타입
     */
    public CategoryDto.Category toCategoryDto(CategoryDocument document) {
        if (document == null) return null;

        CategoryDto.Category.CategoryBuilder builder = CategoryDto.Category.builder()
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl());

        if (document.getChildren() != null && !document.getChildren().isEmpty()) {
            List<CategoryDto.Category> children = document.getChildren().stream()
                    .map(this::toChildCategoryDto)
                    .collect(Collectors.toList());
            builder.children(children);
        }

        return builder.build();
    }

    /**
     * CategoryDocument.ChildCategory 임베디드를 CategoryDto.Category로 변환
     */
    private CategoryDto.Category toChildCategoryDto(CategoryDocument.ChildCategory child) {
        return CategoryDto.Category.builder()
                .id(String.valueOf(child.getId()))
                .name(child.getName())
                .slug(child.getSlug())
                .level(child.getLevel())
                .build();
    }

    /**
     * CategoryDocument를 CategoryDto.Detail로 변환
     * 주의: CategoryDto.Detail.id는 Long 타입
     */
    public CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
        if (document == null) return null;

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
