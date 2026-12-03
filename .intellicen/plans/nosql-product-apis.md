# IntellicenHarness Worker

## 작업 계획

- [x] ProductNoSqlQueryService에 getNewProducts / getPopularProducts 구현 (MongoTemplate 기반, 기존 stub 교체)
- [x] ProductNoSqlQueryService에 카테고리별 상품 조회 메서드 추가 (getProductsByCategory)
- [x] ProductController에 NoSQL 조회 엔드포인트 3개 추가 (new / popular / category products)
- [-] 컴파일 검증 (gradle compileJava) 및 결과 보고

## 근거 및 자문 요약

- 의도/범위: NoSQL(MongoDB) 기반 인기·최신·카테고리별 Product 조회 API 3종 구현. RDB(@Primary)는 유지하고 NoSQL 전용 엔드포인트로 노출.
- 핵심 조사 근거:
  - `ProductNoSqlQueryService`(service/query/nosql/service)에 getNewProducts/getPopularProducts가 `List.of()` stub으로 존재. ProductQueryHandler 인터페이스에 이미 선언됨.
  - `ProductSearchOperationsImpl`이 MongoTemplate + Criteria 쿼리 패턴의 선례. ProductDocument는 createdAt, rating(RatingSummary: average/count), categories(CategoryInfo: id, parent.id) 필드 보유.
  - RDB 선례: ProductQueryRepository.getNewProducts는 createdAt desc limit 5, getPopularProducts는 리뷰 수 기준 상위 5개. NoSQL에서는 rating.count로 대체.
  - `ProductNoSqlMapper.toProductSummaryDto(ProductDocument)`가 이미 존재해 변환 재사용 가능.
  - CategoryDocumentRepository 존재. CategoryDto.Detail, ProductResponse.CategoryProducts 재사용 가능.
  - RDB ProductQueryService가 @Primary이므로 컨트롤러에서 ProductNoSqlQueryService를 직접 주입해 NoSQL 전용 엔드포인트 구성.
- Worker 결정: 기존 stub 교체 + 신규 메서드 추가 방식. 인기 판정 기준은 MongoDB rating.count(리뷰 수)로 RDB 의미와 동일하게 유지.

## 작업 및 산출물 상세

- 변경 대상:
  1. `ProductNoSqlQueryService.java` — getNewProducts: status=ACTIVE, sort createdAt desc + id desc, limit 5. getPopularProducts: rating.count desc, limit 5, rating.count 존재하는 문서만. 둘 다 toProductSummaryDto 매핑.
  2. `ProductNoSqlQueryService.java` — 신규 `getProductsByCategory(Long categoryId, boolean includeSubcategories, PaginationDto.PaginationRequest pageable)`: categories.id == categoryId 또는 (includeSubcategories && categories.parent.id == categoryId) 조건, 페이징 + 카운트, CategoryDocumentRepository로 카테고리 상세 조회(없으면 ResourceNotFoundException), ProductResponse.CategoryProducts 반환.
  3. `ProductController.java` — ProductNoSqlQueryService 주입 후 엔드포인트 추가: GET /api/v1/products/nosql/new, GET /api/v1/products/nosql/popular, GET /api/v1/products/nosql/categories/{categoryId}/products (includeSubcategories 기본 true, @ModelAttribute PaginationDto.PaginationRequest). ApiResponse.success 래핑은 기존 패턴 준수.
- 접근 방식: MongoTemplate Query + Criteria (기존 ProductSearchOperationsImpl 패턴), PageImpl로 페이징.
- 영향 범위: 신규 엔드포인트만 추가, 기존 RDB API 동작 유지.

## 리스크 및 확인 필요

- 누락 가능성: rating 필드가 CDC 동기화로 채워지지 않은 문서는 인기 조회에서 제외됨(의도된 동작).
- 주요 리스크: CategoryDocument 필드 구조가 CategoryDto.Detail과 다를 수 있음 — 자식이 CategoryDocument 실제 필드를 확인 후 매핑.
- Open Questions: 없음 (엔드포인트 경로는 /nosql/ prefix로 RDB API와 구분).
- 검증 기준: `./gradlew compileJava` 성공, 기존 stub 제거 확인.
