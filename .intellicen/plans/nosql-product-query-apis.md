# IntellicenHarness Worker

- [-] NoSQL 조회용 Operations/Service 구현: getNewProducts, getPopularProducts, getCategoryProducts (MongoTemplate 쿼리)
- [-] NoSQL 전용 컨트롤러 신규 생성 및 3개 엔드포인트 노출
- [ ] 컴파일 검증 (gradle compileJava)

## 근거 및 자문 요약

- 의도/범위: NoSQL(MongoDB) 기반 인기/최신/카테고리별 Product 조회 API 3종 구현
- 핵심 조사 근거:
  - `ProductNoSqlQueryService.getNewProducts/getPopularProducts`는 `List.of()` 스텁 (ProductNoSqlQueryService.java:92-100)
  - `ProductDocument`(products 컬렉션)에 createdAt, rating(average/count), categories(CategoryInfo), status 필드 존재
  - `ProductSearchOperationsImpl`의 MongoTemplate+Criteria 패턴 재사용
  - RDB `ProductQueryService`가 `@Primary`이므로 기존 ProductController는 RDB로 라우팅됨 → NoSQL 조회는 별도 컨트롤러로 노출
  - `ProductNoSqlMapper.toProductSummaryDto`로 ProductDocument→ProductSummary 변환 재사용
- Worker 결정: ProductQueryHandler 인터페이스 변경 없이, NoSQL 전용 컨트롤러가 ProductNoSqlQueryService를 직접 주입받아 3개 엔드포인트 제공

## 작업 및 산출물 상세

- 변경 또는 작성 대상:
  1. `ProductNoSqlQueryService`: getNewProducts(createdAt desc, limit 5, ACTIVE), getPopularProducts(rating.average desc, reviewCount desc tie-break, limit 5, ACTIVE) 구현. getCategoryProducts(categoryId, page, perPage) 신규 추가 — `categories.id` 매칭 + status ACTIVE, 페이징, 카테고리 존재 시 CategoryProducts 응답
  2. 신규 `ProductNoSqlController` (`/api/v1/products/nosql`): GET /new, GET /popular, GET /category/{categoryId}
  3. 응답: 신규/인기는 List<ProductDto.ProductSummary>, 카테고리별은 ProductResponse.CategoryProducts 재사용
- 접근 방식: MongoTemplate Query + Criteria (기존 ProductSearchOperationsImpl 스타일), Mapper 재사용
- 영향 범위: 신규 파일 1개 + 기존 서비스 1개 수정. 기존 RDB API 동작에는 영향 없음

## 리스크 및 확인 필요

- 누락 가능성: 카테고리 ID가 ProductDocument.categories[].id 에 저장되는지는 CDC 핸들러(ProductCategoryDMEHandler)가 보장 — 쿼리는 해당 필드 기준
- 주요 리스크: rating 필드가 null인 문서 정렬 시 null 우선 처리 필요 (MongoDB 기본 동작 허용)
- Open Questions: 없음 (엔드포인트 경로는 /api/v1/products/nosql 하위로 결정)
- 검증 기준: `./gradlew compileJava` 성공
