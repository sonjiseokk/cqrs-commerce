package com.example.ecommerce.service.query.discovery;

import org.springframework.data.domain.Sort;

import java.util.Arrays;

/**
 * 신규 NoSQL discovery API(인기/최신/카테고리별 상품 조회) 전용 쿼리 객체.
 * 기존 {@code ProductQuery}와 분리된 discovery 전용 커맨드를 정의한다.
 */
public class ProductDiscoveryQuery {

    /** 인기/최신 상품 조회의 고정 limit */
    public static final int DISCOVERY_LIMIT = 5;

    /** 인기 상품 조회 — 파라미터 없음 (limit 5 고정) */
    public record GetPopularProducts() {
    }

    /** 최신 상품 조회 — 파라미터 없음 (limit 5 고정) */
    public record GetNewProducts() {
    }

    /** 카테고리별 상품 조회 커맨드 */
    public record GetCategoryProducts(
            Long categoryId,
            boolean includeSubcategories,
            int page,       // 0-based
            int size,
            String sort     // 화이트리스트: "createdAt", "price", "name" (기본값 "createdAt")
    ) {
        public GetCategoryProducts {
            // null/blank는 기본값 "createdAt"으로 정규화, 화이트리스트 외 값은 예외 발생
            sort = SortField.resolveOrDefault(sort).key();
        }
    }

    /**
     * 정렬 화이트리스트.
     * API 정렬 키를 ProductDocument 필드 경로와 기본 정렬 방향에 매핑한다.
     * <ul>
     *   <li>"createdAt" → ProductDocument.createdAt (desc 기본)</li>
     *   <li>"price" → ProductDocument.price.basePrice (desc 기본)</li>
     *   <li>"name" → ProductDocument.name (asc 기본)</li>
     * </ul>
     */
    public enum SortField {
        CREATED_AT("createdAt", "createdAt", Sort.Direction.DESC),
        PRICE("price", "price.basePrice", Sort.Direction.DESC),
        NAME("name", "name", Sort.Direction.ASC);

        private final String key;
        private final String documentPath;
        private final Sort.Direction defaultDirection;

        SortField(String key, String documentPath, Sort.Direction defaultDirection) {
            this.key = key;
            this.documentPath = documentPath;
            this.defaultDirection = defaultDirection;
        }

        /** API 정렬 키 (예: "createdAt") */
        public String key() {
            return key;
        }

        /** ProductDocument 필드 경로 (예: "price.basePrice") */
        public String documentPath() {
            return documentPath;
        }

        /** 기본 정렬 방향 */
        public Sort.Direction defaultDirection() {
            return defaultDirection;
        }

        /** 입력 키와 일치하는 SortField를 반환한다. 화이트리스트에 없으면 IllegalArgumentException 발생. */
        public static SortField fromKey(String key) {
            return Arrays.stream(values())
                    .filter(field -> field.key.equals(key))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "지원하지 않는 정렬 키입니다: '" + key + "'. 허용 값: createdAt, price, name"));
        }

        /** 입력 키의 SortField를 반환한다. null/blank이면 기본값(CREATED_AT)을 반환한다. */
        public static SortField resolveOrDefault(String key) {
            if (key == null || key.isBlank()) {
                return CREATED_AT;
            }
            return fromKey(key.trim());
        }
    }

    /**
     * 정렬 값이 화이트리스트에 속하는지 검증한다.
     * 화이트리스트 외 입력 시 IllegalArgumentException이 발생하며, 컨트롤러에서 400으로 변환한다.
     *
     * @param sort 검증할 정렬 키 ("createdAt", "price", "name" 중 하나)
     * @return 매핑된 {@link SortField}
     * @throws IllegalArgumentException 화이트리스트에 없는 경우
     */
    public static SortField validateSort(String sort) {
        return SortField.fromKey(sort);
    }
}