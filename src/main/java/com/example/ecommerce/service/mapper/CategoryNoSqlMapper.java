package com.example.ecommerce.service.mapper;

import com.example.ecommerce.service.dto.CategoryDto;
import com.example.ecommerce.service.query.nosql.entity.CategoryDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * CategoryDocument(MongoDB)를 CategoryDto로 변환하는 매퍼.
 * <p>
 * 기존 {@code CategoryMapper}는 RDB {@code Category} 엔티티 전용 MapStruct 매퍼이므로 수정하지 않고,
 * {@code ProductNoSqlMapper} 스타일로 별도 작성한다.
 */
@Component
@Slf4j
public class CategoryNoSqlMapper {

    /**
     * CategoryDocument를 CategoryDto.Category(트리 노드)로 변환한다.
     * children은 트리 구성 책임이 서비스 레이어에 있으므로 여기서는 설정하지 않는다.
     */
    public CategoryDto.Category toCategoryDto(CategoryDocument document) {
        if (document == null) {
            return null;
        }

        return CategoryDto.Category.builder()
                // CategoryDto.Category.id는 String 타입이므로 Long -> String 변환
                .id(String.valueOf(document.getId()))
                .name(document.getName())
                .slug(document.getSlug())
                .description(document.getDescription())
                .level(document.getLevel())
                .imageUrl(document.getImageUrl())
                .build();
    }

    /**
     * CategoryDocument를 CategoryDto.Detail(카테고리별 상품 조회 응답의 카테고리 정보)로 변환한다.
     */
    public CategoryDto.Detail toCategoryDetail(CategoryDocument document) {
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
            builder.parent(toParentCategory(document.getParent()));
        }

        return builder.build();
    }

    /**
     * CategoryDocument.ParentCategory를 CategoryDto.ParentCategory로 변환한다.
     */
    public CategoryDto.ParentCategory toParentCategory(CategoryDocument.ParentCategory parent) {
        if (parent == null) {
            return null;
        }

        return CategoryDto.ParentCategory.builder()
                .id(parent.getId())
                .name(parent.getName())
                .slug(parent.getSlug())
                .build();
    }
}