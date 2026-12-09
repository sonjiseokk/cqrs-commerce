package com.example.ecommerce.service.query.nosql.service;

import com.example.ecommerce.common.SortParamUtil;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MongoDB 상품 문서 조회용 정렬 필드 리졸버.
 * <p>
 * RDB {@code ProductQueryRepository.toOrderSpecifiers}의 정렬 시맨틱(createdAt / price / name)을
 * {@link ProductDocument}의 중첩 경로로 매핑한다. 매핑에 없는 필드는 RDB와 동일하게
 * {@link IllegalArgumentException}을 던진다.
 * <p>
 * 상품 검색({@code ProductSearchOperationsImpl})과 카테고리별 상품 조회가 함께 재사용하는 공유 헬퍼이다.
 */
public final class ProductSortResolver {

    private static final Map<String, String> FIELD_PATHS = Map.of(
            "createdAt", "createdAt",
            "price", "price.basePrice",
            "name", "name"
    );

    private ProductSortResolver() {
    }

    /**
     * 정렬 파라미터 문자열(예: {@code "created_at:desc"})을 파싱하여 Mongo 정렬로 변환한다.
     * snake_case → camelCase 변환은 {@link SortParamUtil} conventions를 따른다.
     */
    public static Sort resolve(String sortParam) {
        return resolve(SortParamUtil.createBasicSortBySortParams(sortParam));
    }

    /**
     * Spring Data {@link Sort}(camelCase 필드명)를 중첩 문서 경로를 사용한 Mongo 정렬로 변환한다.
     * 정렬이 없으면 unsorted를 반환한다.
     */
    public static Sort resolve(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return Sort.unsorted();
        }

        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            String mappedPath = FIELD_PATHS.get(order.getProperty());
            if (mappedPath == null) {
                throw new IllegalArgumentException("Unsupported sort field for product documents: " + order.getProperty());
            }
            orders.add(order.getDirection() == Sort.Direction.ASC
                    ? Sort.Order.asc(mappedPath)
                    : Sort.Order.desc(mappedPath));
        }

        return Sort.by(orders);
    }
}