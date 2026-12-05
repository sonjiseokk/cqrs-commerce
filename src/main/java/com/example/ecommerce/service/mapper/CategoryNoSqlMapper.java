package com.example.ecommerce.service.mapper;

import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * CategoryDocument(MongoDB) -> CategoryDto 변환 매퍼
 */
@Component
@Slf4j
public class CategoryNoSqlMapper {

    /**
     * 카테고리별 상품 조회 응답 헤더용 변환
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

    /**
     * 카테고리 목록 트리 구성용 변환
     * (CategoryDto.Category.id는 String 타입)
     */
    public CategoryDto.Category toCategoryDto(CategoryDocument document) {
        if (document == null) return null;

        return CategoryDto.Category.builder()
                .id(document.getId() != null ? String.valueOf(document.getId()) : null)
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .build();
    }
}
