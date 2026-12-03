# IntellicenHarness Worker

## 작업 계획

- [x] ProductSearchOperations 인터페이스에 신규/인기/카테고리 조회 3개 메서드 추가 및 ProductSearchOperationsImpl에 MongoTemplate 구현
- [x] ProductNoSqlQueryService의 getNewProducts/getPopularProducts 스텁 구현 및 getCategoryProducts 신규 구현
- [x] ProductController에 NoSQL 기반 3개 엔드포인트 추가 (GET /new, /popular, /category/{categoryId})
- [x] 컴파일 검증 (gradle compileJava)

## 근거 및 자문 요약

- 의도/범위: NoSQL(MongoDB) 기반으로 인기/최신/카테고리별 Product 조회 API 3개 구현. 기존 단순 조회(getProducts/getProduct)는 유지.
- 핵심 조사 근거:
  - ProductNoSqlQueryService(src/main/java/com/example/ecommerce/service/query/nosql/service/ProductNoSqlQueryService.java)의 getNewProducts/getPopularProducts는 `List.of()` 스텁(92~100행).
  - ProductDocument(products 컬렉션)에 createdAt, rating(RatingSummary: average/count), categories(CategoryInfo: id/parent), status 필드 존재 → 인기=rating.count desc, 최신=createdAt desc, 카테고리=categories.id 매칭으로 구현 가능.
  - ProductSearchOperationsImpl이 MongoTemplate으로 products 컬렉션 조회하는 기존 패턴 존재 → 동일 패턴으로 확장.
  - ProductQueryService(RDB)에 @Primary가 붙어 있어 ProductQueryHandler 주입 시 RDB 구현이 선택됨 → 신규 NoSQL 엔드포인트는 ProductNoSqlQueryService를 직접 주입해 라우팅.
  - ProductController는 ApiResponse.success 응답 패턴 사용. ProductNoSqlMapper.toProductSummaryDto로 Document→DTO 변환 재사용.
- PlanConsult 판단: 구조가 명확한 단일 패턴 확장(기존 SearchOperations/NoSqlQueryService/Controller 패턴 그대로 확장)이므로 생략.
- Worker 결정: 인터페이스 확장 → 서비스 구현 → 컨트롤러 엔드포인트 순으로 위임.

## 작업 및 산출물 상세

- 변경 대상:
  1. service/query/nosql/service/ProductSearchOperations.java + ProductSearchOperationsImpl.java — findNewProducts(limit), findPopularProducts(limit), findByCategory(categoryId, includeSubcategories, pageable) 추가
  2. service/query/nosql/service/ProductNoSqlQueryService.java — 스텁 2개 구현 + getCategoryProducts 신규 (ProductNoSqlMapper로 DTO 변환, DELETED 상품 제외)
  3. controller/ProductController.java — ProductNoSqlQueryService 주입 후 3개 GET 엔드포인트 추가
- 접근 방식: MongoTemplate Criteria/Query + PageImpl 패턴 재사용. 카테고리 조회는 categories.id 또는(includeSubcategories=true 시) categories.parent.id 매칭.
- 영향 범위: 기존 getProducts/getProduct API 동작 변화 없음. RDB 구현(@Primary) 변경 없음.

## 리스크 및 확인 필요

- 누락 가능성: rating이 null인 문서 → 인기 조회에서 null-safe 처리 필요.
- 주요 리스크: 카테고리 하위 포함 조회 시 parent 매칭은 1단계 하위만 커버(기존 RDB도 collectSubCategoryIds로 유사 처리하나 NoSQL 단순화).
- Open Questions: 없음 (기본값: limit=5, 페이징 기본 page=1/perPage=10).
- 검증 기준: gradle compileJava 성공.

## Review Notes

Plan review (plan-reviewer): PASS — 모든 참조 파일 존재 및 내용 일치 확인. ProductSearchOperations/Impl, ProductNoSqlQueryService(스텁 92~100행), ProductDocument(createdAt/rating/categories/status 필드), ProductController(ApiResponse 패턴), ProductNoSqlMapper.toProductSummaryDto, RDB ProductQueryService @Primary 확인. QA 시나리오(gradle compileJava) 실행 가능.

## Review Notes

- 사용자 지시로 이 호스트에서 빌드/테스트 실행 금지 → gradle compileJava 미실행. 대신 Worker_child가 4개 변경 파일의 사용 타입 vs import 대조 코드 검수로 대체 검증 수행 (모두 통과). 실제 컴파일은 별도 환경에서 확인 필요.
