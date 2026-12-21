# apps/api — Spring Boot API 서버

사용자, 측정 대상, 정기 측정 스케줄을 관리하고, 측정 작업을 RabbitMQ로 발행하며,
워커가 돌려준 결과를 저장·조회한다. Lighthouse를 직접 실행하지 않는다.

## 스택

- Java 21, Spring Boot 4.1.x
- 빌드: Gradle (Kotlin DSL, `build.gradle.kts`)
- DB: PostgreSQL + Spring Data JPA, 스키마는 Flyway로 관리
- 메시징: Spring AMQP (RabbitMQ)
- 인증: Spring Security OAuth2 Login(GitHub, Google), 세션은 Spring Session JDBC (docs/architecture.md 4.11)
- API 문서: springdoc-openapi (Spring Boot 4 호환 버전)
- 테스트: JUnit 5, Testcontainers (PostgreSQL, RabbitMQ)

## 명령어 (apps/api에서 실행)

- 빌드: `./gradlew build`
- 단위 테스트: `./gradlew test` (`@Tag("integration")` 제외)
- 통합 테스트: `./gradlew integrationTest` (`@Tag("integration")`만, Docker 필요)
- E2E: `./gradlew e2eTest` (`@Tag("e2e")`만, Docker 필요. worker 이미지를 먼저 빌드한다)
- 실행: `./gradlew bootRun` (먼저 루트에서 `docker compose -f infra/docker-compose.yml up -d`)

## 패키지 구조

도메인별로 나누고, 각 도메인 안에서 계층을 나눈다.

```
com.lighttrace.api
├── audit/         측정 요청, 결과 저장·조회, 내 측정 기록(/api/v1/me/audits)
│   ├── web/         컨트롤러, 요청·응답 DTO
│   ├── service/     비즈니스 로직, 트랜잭션 경계
│   ├── domain/      엔티티, 도메인 로직
│   ├── repository/  Spring Data JPA 리포지토리
│   └── messaging/   audit.request 발행, audit.result·audit.dlq 수신
├── target/        측정 대상 URL, 정기 측정 스케줄
├── user/          사용자, 로그인(OAuth 사용자 → app_user), /api/v1/auth·/api/v1/me
├── kwcag/         KWCAG 검사항목 목록과 Lighthouse 매핑(KwcagCatalog). packages/kwcag/data를 빌드가 리소스로 복사한다. 계산은 audit/service/KwcagReport
└── common/        에러 처리, URL 검증, 공통 설정
    ├── config/      AMQP(큐·exchange·DLX 선언), JPA, OpenAPI 설정
    └── security/    SecurityConfig(인가 규칙·CSRF·OAuth), 로그인 공급자, @CurrentUserId, 사용자 세션
```

- 다른 도메인의 `repository`를 직접 호출하지 않는다. 필요하면 그 도메인의 `service`를 통한다
- 새 도메인을 추가할 때도 같은 구조를 따른다

## API 규칙

- 엔티티를 API 응답으로 그대로 내보내지 않는다. 요청·응답은 `web/` 안의 DTO(Java record)로 정의한다
- 에러 응답은 Spring의 `ProblemDetail`(RFC 9457) 형식으로 통일하고, `common`의 `@RestControllerAdvice`에서 처리한다
- 입력 검증은 Bean Validation(`@Valid`)을 쓴다
- 엔드포인트는 `/api/v1/...` 아래에 두고, springdoc 어노테이션으로 설명을 단다
- web은 커밋된 OpenAPI 문서 `openapi.json`에서 타입을 생성한다. 그래서 응답 DTO는 다음을 지킨다 (`common/config/OpenApiConfig`, `OpenApiSnapshotTests`, `OpenApiDocsTests`)
  - 응답에서 참조되는 스키마의 필드는 모두 required로 표시된다(Jackson이 null까지 내보내므로). null이 될 수 있는 필드에는 jspecify `@Nullable`을 단다. 빠뜨리면 web 타입이 non-null이 된다
  - 요청 DTO의 required는 Bean Validation(`@NotBlank` 등)이 정한 그대로다. 요청과 응답에 같은 DTO를 쓰면 응답 기준(전부 required)이 되니 나눠 둔다
  - 에러 응답(`@ApiResponse` 4xx)에는 `content`로 `ProblemDetail` 스키마를 단다
  - 컨트롤러·DTO를 바꾸면 `./gradlew test`가 `openapi.json`을 갱신한다(`OpenApiSnapshotTests`, 컨트롤러와 springdoc만 띄워 Docker 불필요). `CI=true`에서는 갱신하지 않고 다르면 실패한다. 갱신된 `openapi.json`과, web 명령(`pnpm --filter @lighttrace/web typecheck` 등)이 다시 만든 `schema.d.ts`를 함께 커밋한다
  - 파일을 쓰는 테스트는 `OpenApiSnapshotTests` 하나다. 전체 앱 문서와 같은지는 `OpenApiDocsTests`(integration)가 쓰지 않고 비교만 하며, 다르면 로컬에서도 실패한다. 실패하면 슬라이스(`@WebMvcTest`)에 뜨지 않는 springdoc 설정(새 컨트롤러, `@Bean OpenAPI` 등)이 있는지 보고 슬라이스에 `@Import`한다
  - `openapi.json`이 없으면 만들지 않고 실패한다(작업 디렉터리를 잘못 잡았을 때 엉뚱한 곳에 생기지 않게). 경로는 Gradle이 시스템 속성으로 넘긴다
- `@Transactional`은 service 계층에만 붙인다

## 인증 규칙

- 인가 규칙은 `common/security/SecurityConfig` 한 곳에 둔다. 적지 않은 경로는 로그인이 필요하다. 공개할 엔드포인트를 만들면 거기에 `permitAll`로 적는다
- 로그인한 사용자 ID는 컨트롤러 파라미터에 `@CurrentUserId long userId`(로그인 필요, 없으면 401) 또는 `@CurrentUserId @Nullable Long userId`(없으면 null)로 받는다. OpenAPI 문서에는 나오지 않는다. 다른 도메인에는 ID 값만 넘기고 user 엔티티를 넘기지 않는다
- 세션 쿠키 속성(HttpOnly, SameSite, Max-Age)은 `SessionCookieConfig`의 customizer에서 정한다. `server.servlet.session.cookie.*`는 MockMvc 테스트에 적용되지 않아 쓰지 않는다
- 세션 principal은 `LoginUser.principal(id, name)`로 만든 `DefaultOAuth2User`다(속성은 사용자 ID와 이름만). 세션은 JDK 직렬화로 DB에 저장되므로 세션에 넣는 객체를 우리 클래스로 바꾸면 기존 세션을 읽지 못한다
- 미인증·CSRF 실패·거부는 보안 필터가 `GlobalExceptionHandler`로 넘겨 ProblemDetail(401·403)이 된다. 로그인 페이지로 리다이렉트하지 않는다
- 로그인 공급자를 늘리면 `LoginProvider`에 추가한다(registration, 고유 ID·이름을 꺼내는 법). 키는 `lighttrace.auth.clients.<id>`이고, 키가 없는 공급자는 등록되지 않는다(`LoginClients`)

## DB 규칙

- 스키마 변경은 항상 Flyway 마이그레이션 파일로 한다 (`src/main/resources/db/migration/V{번호}__{설명}.sql`)
- 이미 적용된 마이그레이션 파일은 수정하지 않는다. 바꿀 게 있으면 새 버전 파일을 추가한다
- `audit` 행은 측정 결과 수신과 동시에 바뀔 수 있다. 결과 반영은 행을 잠그고(`findByIdForUpdate`), 다른 컬럼을 바꿀 때는 엔티티를 읽어 저장하지 말고 그 컬럼만 update한다. JPA가 모든 컬럼을 써서 도착한 결과를 되돌릴 수 있다 (`AuditRepository.removeFromHistory`)
- `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`를 유지한다

## 메시징 규칙

- 큐, exchange, DLX 선언은 `common/config`의 AMQP 설정 클래스 한 곳에서만 한다
- 메시지는 Jackson으로 JSON 직렬화하고, 형식은 `packages/schema`를 따른다
- `audit.result` 수신 시 `jobId`로 이미 저장된 결과인지 먼저 확인한다 (멱등 처리)
- 형식을 믿을 수 없는 메시지를 받는 리스너(`audit.dlq`)는 `@RabbitListener` 대신 `MessageListener`로 등록한다. `@RabbitListener`는 메서드 호출 전에 Jackson 변환을 해서, JSON이 아니거나 `__TypeId__` 클래스가 신뢰 패키지 밖인 메시지는 리스너에 닿기 전에 버려진다 (`AuditDeadLetterListener`)
- `@TransactionalEventListener(AFTER_COMMIT)`에서 부르는 DB 변경 service 메서드는 `REQUIRES_NEW`로 둔다. 기본값(REQUIRED)은 이미 끝난 트랜잭션에 합류해 커밋되지 않는다 (`AuditService.failPublish`)

## 그 밖의 규칙

- 사용자 입력 URL은 저장 전에 `common/url`의 `@PublicUrl`로 검사한다 (http/https만 허용, localhost·사설 IP·링크 로컬 차단, 기준은 `PublicUrlPolicy`). 워커에서도 한 번 더 검사하므로 차단 기준을 바꾸면 `apps/worker/src/url/url-guard.ts`와 양쪽 테스트 케이스도 함께 바꾼다
- `@WebMvcTest`에서 `@PublicUrl`이 붙은 요청을 다루면 `@Import(UrlPolicyConfig.class)`와 `@MockitoBean HostResolver`로 DNS를 대체한다. 통합 테스트는 측정 대상 호스트를 `lighttrace.url-policy.allowed-hosts`에 넣는다
- 정기 측정 스케줄(`@Scheduled`)에는 ShedLock을 붙여 여러 인스턴스에서 중복 실행되지 않게 한다
- 큐·DB 연동 코드는 Testcontainers(`@ServiceConnection`)로 통합 테스트를 작성하고 클래스에 `@Tag("integration")`을 붙인다. 공용 컨테이너 설정은 `TestcontainersConfiguration`을 `@Import`한다. 태그가 없으면 `test` 태스크와 Stop 훅에서 Docker를 찾다가 실패한다. service 로직은 단위 테스트로 검증한다
- 실제 worker 컨테이너가 필요한 테스트는 `@Tag("e2e")`를 붙인다 (`AuditFlowE2ETests` 참고)
- `@WebMvcTest` 슬라이스에는 `@WebSecuritySlice`를 붙인다. 슬라이스는 `SecurityConfig`를 스스로 찾지 않아, 빼면 Spring Boot 기본 보안(모든 요청 인증, 폼 로그인)으로 돈다
- 로그인한 요청은 `.with(TestLogins.loginAs(userId))`, POST·DELETE는 `.with(csrf())`를 붙인다(spring-security-test). 실제 OAuth 흐름은 테스트하지 않는다
- spring-security-test의 `csrf()`는 컨텍스트에 공유된 CsrfFilter의 저장소를 세션 기반 테스트 저장소로 바꿔 끼운다. 그 뒤로 같은 컨텍스트의 모든 요청이 세션을 만들므로, 세션이 생기지 않는지 보는 테스트는 컨텍스트를 나누고 `csrf()` 대신 쿠키 값을 헤더로 보낸다 (`AnonymousRequestTests`)
- 큐 메시지를 다루는 테스트는 `MessageSchemas.assertValid`로 `packages/schema`의 스키마에 맞는지 확인한다
- 소비자가 ack 없이 죽는 상황은 `CachingConnectionFactory.getRabbitConnectionFactory().newConnection()`으로 연 연결을 닫아 흉내 낸다. Spring 캐시 채널은 `close()`해도 실제로 닫히지 않아 메시지가 큐로 돌아가지 않는다
- `JdbcTemplate` SQL에서 jsonb의 `?` 연산자는 JDBC 파라미터 자리로 해석된다. `-> 'key' is null` 같은 식으로 바꿔 쓴다
