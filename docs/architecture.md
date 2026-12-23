# LightTrace 아키텍처

## 1. 개요

LightTrace는 웹사이트의 성능·접근성을 Lighthouse로 정기 측정하고, 점수 추이를 추적하며,
접근성 결과를 한국형 웹 콘텐츠 접근성 지침(KWCAG) 기준으로 풀어서 보여주는 서비스다.

### 해결하려는 문제

- Lighthouse 결과는 실행 시점의 스냅샷일 뿐이라, 점수가 언제 어떻게 바뀌었는지 알기 어렵다
- 기존 모니터링 도구(DebugBear, SpeedCurve 등)는 영어권 개발자 대상이고 유료다
- 국내에서 필요한 KWCAG 기준으로 접근성 결과를 정리해 주는 도구가 거의 없다

### 차별점

1. **KWCAG 매핑**: Lighthouse 접근성 항목을 KWCAG 조항에 연결해 "어느 조항을 위반했는지" 보여준다
2. **정기 측정과 추이**: 한 번 재고 끝이 아니라 주기적으로 측정해 점수 변화를 추적한다

### 범위에서 제외 (당분간)

- 로그인이 필요한 페이지 측정
- 실사용자 데이터(RUM) 수집
- 사이트 전체 자동 크롤링

## 2. 구성 요소

```
┌──────────┐     HTTP      ┌──────────────┐
│ apps/web │ ────────────→ │   apps/api   │ ──────────┐
│ (React)  │               │ (Spring Boot)│           │
└──────────┘               └──────┬───────┘           │
                                  │ ▲                 ▼
                    audit.request │ │ audit.result ┌────────────┐
                                  ▼ │              │ PostgreSQL │
                           ┌────────┴─────┐        └────────────┘
                           │   RabbitMQ   │
                           └──────┬───────┘
                                  │ ▲
                                  ▼ │
                           ┌────────┴──────┐
                           │  apps/worker  │  × N
                           │ (Node + Chrome│
                           │  + Lighthouse)│
                           └───────────────┘
```

| 구성 요소         | 역할                                                                      |
| ----------------- | ------------------------------------------------------------------------- |
| `apps/web`        | 측정 요청, 리포트, 점수 추이, KWCAG 위반 목록 화면                        |
| `apps/api`        | 사용자·측정 대상·스케줄 관리, 측정 작업 발행, 결과 저장·조회              |
| `apps/worker`     | 큐에서 작업을 받아 Lighthouse 실행, 결과 발행. 측정 외 로직은 두지 않는다 |
| `packages/schema` | 큐 메시지 JSON Schema. api와 worker 사이의 유일한 계약                    |
| `packages/kwcag`  | KWCAG 검사항목 목록과 Lighthouse 접근성 audit 매핑(4.12)                  |
| RabbitMQ          | 측정 작업 분배, 결과 전달, 처리하지 못한 메시지 보관(DLQ)                 |
| PostgreSQL        | 사용자, 측정 대상, 측정 결과 저장                                         |

## 3. 측정 흐름

1. 사용자가 URL로 측정을 요청하거나, 스케줄러가 정기 측정 시점에 도달한다
2. api가 URL을 검증하고 `jobId`를 발급해 `audit.request` 큐에 발행한다
3. worker가 작업을 하나 꺼내(prefetch 1) URL을 다시 검증한 뒤 Lighthouse를 실행한다. 실패하면 같은 작업 안에서 다시 실행하고, 3회 실패하면 마지막 원인을 담은 FAILED 결과를 만든다 (4.9)
4. worker가 결과(SUCCESS 또는 FAILED)를 `audit.result` 큐에 발행하고, 발행에 성공하면 원래 작업을 ack한다
5. api가 결과를 받아 `jobId` 기준으로 멱등 저장한다
6. worker나 api가 처리하지 못한 메시지(형식 오류, 처리 도중 반복된 크래시)는 `audit.dlq`로 가고, api가 이를 받아 해당 측정을 FAILED로 표시한다

### 메시지 예시 (초안, 확정 스키마는 `packages/schema`)

```json
// audit.request
{
  "version": 1,
  "jobId": "01JF3K...",
  "url": "https://example.com",
  "categories": ["performance", "accessibility"],
  "requestedAt": "2026-12-08T09:00:00Z"
}

// audit.result
{
  "version": 1,
  "jobId": "01JF3K...",
  "status": "SUCCESS",
  "scores": { "performance": 0.82, "accessibility": 0.91 },
  "lhr": { "...": "Lighthouse Result 원본 또는 필요한 부분" },
  "measuredAt": "2026-12-08T09:01:12Z"
}

// audit.result (측정 실패. 재시도해도 소용없는 실패는 바로, 그 밖의 실패는 3회 실행해 본 뒤 보낸다)
{
  "version": 1,
  "jobId": "01JF3K...",
  "status": "FAILED",
  "error": { "code": "BLOCKED_URL", "message": "사설 IP 대역으로 연결되는 주소는 측정할 수 없습니다" },
  "measuredAt": "2026-12-08T09:00:03Z"
}
```

- `jobId`는 ULID다 (시간순 정렬이 되고 URL에 그대로 쓸 수 있다)
- 메시지에는 정의되지 않은 필드를 넣을 수 없다. 필드를 하나 추가하는 것도 형식 변경이므로 `version`을 올린다

### 큐 토폴로지

api의 `common/config/AmqpConfig`에서만 선언한다. worker는 선언하지 않고 큐가 있는지만 확인하며, 없으면 api가 뜰 때까지 재시도한다.

```
exchange "audit" (direct, durable)
  ├─ routing key "audit.request" → queue "audit.request"  (api 발행, worker 소비)
  └─ routing key "audit.result"  → queue "audit.result"   (worker 발행, api 소비)
exchange "audit.dlx" (direct, durable)
  └─ routing key "audit.request", "audit.result" → queue "audit.dlq"  (api 소비)
```

- 큐는 모두 quorum queue, 메시지는 persistent다
- `audit.request`·`audit.result`는 `x-dead-letter-exchange=audit.dlx`, `x-delivery-limit=2`다. dead-letter된 메시지는 원래 routing key를 유지하므로 `audit.dlq` 하나에 두 키를 바인딩했다
- worker는 confirm 채널로 결과를 발행하고, 브로커 확인을 받은 뒤 작업을 ack한다. api도 `audit.request`를 발행한 뒤 브로커 확인을 기다리고, 실패하면 측정을 `PUBLISH_FAILED`로 FAILED 처리한다
- 처리할 수 없는 메시지는 양쪽 모두 다시 큐에 넣지 않는다 (worker는 `nack(requeue=false)`, api는 `default-requeue-rejected=false`). 거부된 메시지는 곧바로 `audit.dlq`로 간다
- 소비자가 ack하지 못하고 죽으면 메시지가 큐로 돌아오고, 이것이 세 번째 전달까지 반복되면(delivery-limit 2) `audit.dlq`로 간다. 결과 발행 실패로 worker가 계속 재시작하는 경우도 여기서 끊긴다
- 큐 종류나 인자를 바꾸면 같은 이름의 기존 큐와 충돌해 api가 뜨지 않는다. 로컬에서는 `docker compose -f infra/docker-compose.yml down -v`로 지우거나 관리 UI에서 큐를 지운 뒤 다시 띄운다

## 4. 기술 결정

각 결정은 고려한 선택지와 이유를 함께 남긴다. 결정이 바뀌면 이 섹션을 수정한다.

### 4.1 Spring API + Node 측정 워커로 분리

- **결정**: 비즈니스 로직은 Spring Boot, Lighthouse 측정은 별도 Node 워커가 맡는다
- **고려한 선택지**
  - Spring 단독 (`ProcessBuilder`로 Lighthouse CLI 실행): Chrome이 무거워 API 서버 응답에 영향을 주고, CLI 출력 파싱에 의존하게 된다
  - Node 단독 (NestJS 등): 개발은 가장 빠르지만, Spring으로 실서비스를 운영하는 경험도 이 프로젝트의 목표에 포함된다
- **이유**: Lighthouse는 Node 패키지라 워커는 Node가 자연스럽고, 측정 부하를 API 서버와 분리하면 워커만 독립적으로 늘릴 수 있다

### 4.2 측정은 직접 실행 (PageSpeed Insights API 대신)

- **결정**: 워커가 Lighthouse를 직접 실행한다
- **고려한 선택지**: PageSpeed Insights API는 인프라 없이 바로 쓸 수 있지만, Lighthouse 설정을 바꿀 수 없고 공개 URL만 측정 가능하며 호출 할당량이 있다
- **이유**: 측정 설정(throttling, 카테고리)을 통제해야 점수 추이를 일관되게 비교할 수 있다. MVP를 빠르게 검증해야 하면 임시로 PSI API를 쓸 수 있다

### 4.3 메시지 큐는 RabbitMQ

- **결정**: RabbitMQ로 측정 작업과 결과를 주고받는다
- **고려한 선택지**
  - BullMQ: Node 전용 포맷이라 Spring에서 작업을 발행하기 어렵다
  - Kafka: 이벤트 스트리밍용이라 작업 큐에 맞지 않는다. 측정이 길어 컨슈머 리밸런싱 위험이 있고, 병렬성이 파티션 수에 묶이며, 재시도·DLQ를 직접 만들어야 하고, 운영 비용이 크다
  - AWS SQS: 관리형이라 운영 부담이 없지만 AWS에 묶이고 로컬 개발에 별도 도구가 필요하다
  - Redis Streams: 가볍지만 재시도와 죽은 워커의 작업 회수를 직접 구현해야 한다
- **이유**: 작업 단위 ack, prefetch, DLX가 기본 제공되고, Spring AMQP와 Node amqplib 모두 지원이 좋다
- **나중에 다시 볼 것**: 알림, 리더보드, 회귀 감지처럼 측정 완료 이벤트를 쓰는 기능이 여럿 생기면 `audit.completed` 이벤트 전파용으로 Kafka 도입을 검토한다. 작업 분배는 계속 RabbitMQ가 맡는다

### 4.4 결과는 큐로 돌려받는다

- **결정**: worker는 api를 직접 호출하지 않고 `audit.result` 큐에 결과를 발행한다
- **이유**: api가 잠시 내려가 있어도 결과가 유실되지 않고, worker가 api 주소를 몰라도 된다

### 4.5 API 서버 내부 구성

- **결정**: Java 21 + Spring Boot 4.1.x, Gradle(Kotlin DSL), 도메인별 패키지, Spring Data JPA + Flyway, Spring AMQP, `ProblemDetail` 에러 응답, springdoc-openapi
- **세부 결정과 이유**
  - **Gradle (Kotlin DSL)**: Maven보다 빌드 스크립트가 간결하고, Kotlin DSL은 IDE 자동완성과 타입 검사가 된다
  - **도메인별 패키지** (`audit`, `target`, `user`): 계층형(`controller/service/repository`를 최상위로)보다 기능 단위로 코드가 모여 있어, 도메인이 늘어나도 찾기 쉽고 나중에 분리하기도 쉽다
  - **Spring Data JPA**: 이 서비스의 데이터는 대부분 단순 CRUD와 기간별 조회라 JPA로 충분하다. 고려한 MyBatis는 SQL을 직접 통제할 수 있지만 매핑 코드가 늘어나고, jOOQ는 이 규모에 비해 설정 부담이 크다. 점수 추이처럼 복잡한 집계 쿼리가 생기면 해당 부분만 네이티브 쿼리를 쓴다
  - **Flyway**: 스키마 변경 이력을 SQL 파일로 남겨 재현 가능하게 한다. JPA의 `ddl-auto`로 스키마를 만들지 않는다
  - **ProblemDetail (RFC 9457)**: Spring이 기본 지원하는 표준 에러 형식이라 별도 에러 응답 클래스를 만들 필요가 없고, 프론트에서도 일관되게 처리할 수 있다
  - **springdoc-openapi**: 컨트롤러에서 OpenAPI 문서를 생성해 프론트 개발 시 API 계약으로 쓴다
- 세부 규칙은 `apps/api/CLAUDE.md`

### 4.6 프론트엔드 구성

- **결정**: TypeScript + React + Vite SPA, TanStack Router, TanStack Query(서버 상태), Zustand(클라이언트 상태), Tailwind CSS, React Hook Form + Zod, Recharts, OpenAPI 기반 타입 생성
- **세부 결정과 이유**
  - **Vite SPA**: 화면 대부분이 로그인 후 쓰는 대시보드라 서버 렌더링이 필요 없다. 공개 리더보드처럼 검색 노출이 중요한 페이지가 생기면 그 부분만 별도로 검토한다
  - **TanStack Router**: 경로, 경로 파라미터, search params까지 타입 검사가 되어 잘못된 링크를 컴파일 단계에서 잡는다. 리포트 필터와 기간을 search params에 두면 Zod로 검증된 상태를 링크로 그대로 공유할 수 있어, 리포트 공유가 핵심인 이 서비스와 잘 맞는다. 라우트 loader에서 TanStack Query 캐시를 미리 채우는 연동도 자연스럽다. React Router는 사용자층이 더 넓지만 search params 타입 안전성을 직접 챙겨야 한다
  - **상태 위치 세 갈래**: 서버 데이터는 TanStack Query, 공유할 만한 화면 상태(필터, 기간, 정렬)는 URL search params, 나머지 UI 상태(열린 패널, 비교 대상 선택)는 Zustand에 둔다. 서버 데이터를 전역 스토어에 복사하면 동기화 문제가 생기고, 필터를 스토어에만 두면 링크로 공유할 수 없기 때문이다
  - **측정 진행 상태는 폴링**: 측정은 수십 초~몇 분 걸리므로 `refetchInterval` 폴링으로 충분하다. 실시간성이 더 중요해지면 SSE를 검토한다
  - **OpenAPI 타입 생성** (openapi-typescript + openapi-fetch): springdoc이 만든 문서에서 타입을 생성하면 api와 web의 타입이 어긋나지 않는다
  - **기능별 폴더 구조**: 측정, 대상, KWCAG처럼 기능 단위로 코드를 모아 api 서버의 도메인별 패키지와 구조를 맞춘다
  - **OpenAPI 문서를 타입 생성에 맞춘다**: springdoc 기본 문서는 `required`가 없어 모든 필드가 선택 필드(`?`)로 생성되는데, 실제 응답은 필드를 빼지 않고 null을 담는다. api의 `OpenApiConfig`가 응답에서 참조되는 스키마(참조를 따라 닿는 것까지)의 모든 속성을 required로 표시하고, null이 될 수 있는 필드는 jspecify `@Nullable`로 `type: [..., "null"]`이 되게 했다(springdoc `java-nullable-property-customizer`). 생성 타입은 `field: T` 또는 `field: T | null`이다. 에러 응답에는 ProblemDetail 스키마를 달아 openapi-fetch의 에러 타입이 된다. 요청 DTO는 Bean Validation이 정한 required를 그대로 둔다. 고려한 Jackson `NON_NULL`(null 필드 생략)은 선택 필드 타입과 맞지만 api 응답 형식이 바뀐다
  - **OpenAPI 문서를 파일로 커밋하고, 타입은 그 파일에서 자동 생성한다**: api의 `openapi.json`이 HTTP API의 계약 파일이다(큐 메시지의 `packages/schema`와 같은 방식)
    - api: `OpenApiSnapshotTests`가 컨트롤러와 springdoc만 띄워(Docker 불필요) 문서를 만들고 `openapi.json`과 비교한다. 로컬에서는 다르면 파일을 다시 쓰고, CI(`CI=true`)에서는 실패한다. DTO를 바꾼 개발자는 평소처럼 `./gradlew test`만 돌리면 된다. 전체 앱의 문서가 같은지는 `OpenApiDocsTests`(integration)가 같은 파일과 비교만 해서 확인한다(파일을 쓰는 곳은 하나로 둔다)
    - web: `dev`·`test`·`typecheck`·`build`·`e2e`가 먼저 `openapi.json`에서 `schema.d.ts`를 생성한다. DTO 변경이 web 코드를 깨면 web 타입 검사에서 바로 드러난다. `schema.d.ts`도 커밋해 클론 직후 IDE가 타입을 알고 PR diff에 타입 변화가 보이게 한다
    - CI(4.13): `CI=true ./gradlew test`로 문서가 최신인지, `pnpm --filter @lighttrace/web check:api-types`로 생성 타입이 커밋본과 같은지, `pnpm typecheck`로 web 코드가 새 타입에 맞는지 검사한다
    - 고려한 선택지: api 서버에서 매번 문서를 받아 생성하는 방식은 서버(DB·RabbitMQ 포함)를 띄워야 하고 갱신을 잊기 쉽다. pre-commit 훅에서 생성하면 커밋마다 Spring을 띄워야 한다. springdoc Gradle 플러그인도 앱 전체를 띄운다
  - **TypeScript 해석**: Vite가 번들하므로 web만 `moduleResolution: Bundler`(확장자 없는 상대 import)를 쓴다. 나머지 패키지는 Node에서 바로 실행하므로 NodeNext를 유지한다
  - **테스트**: 단위·라우트 테스트는 Vitest + Testing Library(jsdom)로 실제 라우터와 loader를 거쳐 그리고 fetch만 바꾼다. E2E는 Playwright로 프로덕션 빌드를 띄우고 `page.route`로 api 응답을 고정한다. 화면·접근성 검사를 api·worker와 떼어 빠르게 돌리기 위해서고, 실제 측정 흐름 전체는 api의 `e2eTest`(4.8)가 맡는다. E2E는 브라우저 설치가 필요해 루트 `pnpm test`에 넣지 않았다
  - **앱 자체의 접근성**: 접근성 측정 서비스이므로 앱이 먼저 기준을 지킨다. 컴포넌트 테스트는 역할 기반 쿼리를 쓰고, E2E에 axe 검사(WCAG 2.2 AA + best-practice)를 넣는다. ESLint에 jsx-a11y strict 규칙을 켠다. 한 글자 단축키(장부의 J/K)는 장부 행의 펼침 버튼에 포커스가 있을 때만 동작한다(WCAG 2.1.4, axe로는 잡히지 않는다). 펼친 상세 안에서 누른 글자도 잡지 않아, 원인 목록에서 J를 눌러 열어 둔 원인이 닫히는 일이 없다
  - **글꼴은 Pretendard를 직접 호스팅한다**: `pretendard` npm 패키지의 가변 글꼴 동적 서브셋 CSS를 번들에 넣는다(OFL 1.1). 한글 글꼴은 수 MB라 유니코드 범위별 조각(92개, 각 수십 KB)으로 나눈 서브셋을 써서 화면에 나온 글자의 조각만 받는다. CDN을 쓰지 않아 외부 요청과 가용성에 기대지 않는다
  - **결과 리포트의 화면 상태는 search params**: 카테고리 탭(`category`)과 펼친 audit(`open`)을 URL에 두어, 링크를 공유하면 같은 탭과 같은 행이 펼쳐진 채로 열린다 (`features/audit/model/search.ts`). KWCAG 검사항목 탭은 `category=kwcag`이고 `open`은 검사항목 번호다
  - **KWCAG 결과 화면** (4.12, `features/kwcag`): 감점 장부의 KWCAG 열, 접근성 탭 뒤의 검사항목 탭, 점수 칸 한 줄로 보여 준다
    - 장부의 KWCAG 열에는 이은 검사항목 번호를 매핑 순서(주된 검사항목이 앞)로 적고, 번호를 누르면 그 검사항목을 펼친 검사항목 탭으로 간다. 누른 링크가 사라지므로 이때만 펼친 검사항목으로 포커스를 옮긴다. 공유 링크를 처음 열 때는 접근성 탭의 `open`처럼 포커스를 옮기지 않아 건너뛰기 링크부터 읽힌다. audit ID는 펼친 상세로 옮겼다
    - 검사항목 탭은 33개를 원문 순서로 모두 그리고, 상태 요약, 자동 검사의 한계, 판 정보를 위에 둔다. 펼치면 원문 요구 문장, 자동 검사 범위, 이은 audit(위반 · 참고 · 직접 확인 안내)을 보여 주고, audit을 펼치면 그 audit의 상세(위반 요소)를 audit 기능의 상세 조회로 연다. 검사항목이 없는 접근성 audit은 실패·오류와 매핑에 없는 것만 적는다
    - 검사항목별 감점은 합하지 않는다. 한 audit이 여러 검사항목에 이어져(`link-name`은 6.4.3·5.1.1) 합하면 중복되고, 감점의 기준은 장부 하나로 둔다
    - 점수 칸에는 접근성 점수 아래 위반 수(판정 못 한 검사항목이 있으면 그 수도)와 "자동 검사는 33개 중 16개만 일부 확인"을 둔다. 판정 못 함을 빼면 위반 관계 audit이 오류로 끝난 측정이 "위반 0개"로만 보인다. 고려한 "탭 안에서만 알리기"는 점수만 보고 떠나는 사람이 한계를 모른다
    - 좁은 화면에서 KWCAG 열은 다른 접는 열처럼 너비 0으로 접지만, 링크라서 칸 안의 내용은 `display: none`으로 빼고 적요 아래 줄에서만 읽고 누르게 한다. `sr-only`로 남기면 보이지 않는 링크에 포커스가 간다
    - audit 기능이 검사항목 탭을 쓰고 검사항목 탭은 audit 상세를 써야 해서, 상세는 리포트가 렌더 함수로 넘긴다(기능끼리 서로의 내부 파일을 import하지 않는다). 두 기능이 함께 쓰는 장부 칸 스타일·펼침 꺾쇠·Lighthouse 문구 렌더러는 `shared/ui`로, 문구 파서는 `shared/lib`로 옮겼다
  - **측정 중·실패에도 완료 화면과 같은 장부 격자**: 탭과 열을 처음부터 그려 두어, 측정이 끝나면 칸만 채워지고 격자는 움직이지 않는다. 표는 `table-layout: fixed`라 행을 펼쳐도 열이 밀리지 않는다. 좁은 화면에서 줄이는 열도 `display: none`으로 빼지 않고 너비 0으로 접는다. 빼면 펼친 상세 행의 `colSpan`이 열 수보다 커져 열이 밀린다. 측정 중에는 리포트가 없으므로 탭은 api가 늘 요청하는 카테고리(`AuditService.CATEGORIES`)를 web 상수(`REQUESTED_CATEGORIES`)로 옮겨 그린다. 사용자가 카테고리를 고르게 되면 요청한 카테고리를 응답에 담고 이 상수를 없앤다. COMPLETED인데 리포트가 없으면(`audit.result` v1에서 SUCCESS의 `lhr`는 필수가 아니다) "리포트 내용 없음"과 다시 측정을 보여 준다
  - **측정 요청 화면(`/`)은 입력과 예시 장부 두 단**: 왼쪽에 큰 주소 입력과 측정 방식, 오른쪽에 실제 측정 하나(www.naver.com 접근성 85점)의 감점 장부를 "예시"로 표시해 리포트를 읽는 법을 보여 준다(`features/audit/model/example.ts`). 상단 바의 주소 입력은 이 화면에서 숨겨 입력칸을 하나로 둔다. 측정 카테고리는 고를 수 없다(api가 늘 접근성·성능을 요청)
  - **로그인 상태와 화면** (4.11): 루트 loader가 내 정보(`GET /api/v1/me`, 401이면 null)를 먼저 불러 처음부터 로그인 여부에 맞게 그린다(`features/auth`). 내 정보를 받지 못하면(api가 내려간 경우 등) 화면 전체를 오류로 만들지 않고 로그인하지 않은 것으로 그려서, 이 쿼리는 `useSuspenseQuery` 대신 `useQuery`로 읽는다(`useMe`). 최근 측정 기록도 같은 이유로 `useQuery`다
    - 로그인하지 않은 사람에게도 측정 요청 화면의 입력칸을 그대로 보여 준다. 측정하기를 누르면 주소 형식만 검사하고 `/login`으로 보내며, 로그인하면 그 주소가 채워진 `/?url=`로 돌아온다. 측정은 다시 눌러야 시작한다(로그인 화면을 거쳐 온 요청을 저절로 보내지 않는다). 무엇을 하는 서비스인지 첫 화면에서 보이게 하려는 것이다. 고려한 "입력칸 자리에 로그인 안내"는 로그인이 필요하다는 점이 가장 분명하지만, 무엇을 입력하는지를 예시로만 알 수 있다. 돌아갈 경로는 api와 같이 2048자까지라, 주소를 두 번 퍼센트 인코딩한 길이가 이를 넘으면(한글이 많은 긴 주소 등) 주소를 잇지 못하고 빈 입력칸으로 돌아온다
    - 로그인한 줄 알았는데 세션이 끝나 측정 요청이 401이면 같은 길로 보낸다. 리포트의 "다시 측정"은 로그인 전이면 "로그인하고 다시 측정" 링크다
    - 로그인 화면(`/login`)은 측정 요청 화면과 같은 왼쪽 단에 공급자 버튼만 둔다. 버튼은 각 공급자의 공식 모양(GitHub 검정, Google 흰 바탕에 네 색 로고)이고, api가 알려 주는 공급자(`/api/v1/auth/providers`)만 보여 준다. `?redirect=`는 api의 `LoginRedirect`와 같은 기준(같은 출처 경로)으로 다시 검사한다. 상단 바의 로그인 링크와 측정 입력칸은 이 화면에서 숨긴다
    - 상단 바 오른쪽 끝은 계정 링크 하나(로그인 전 "로그인", 로그인 후 내 이름 → `/account`)다. 로그아웃과 계정 삭제는 계정 화면에서 하고, 삭제는 네이티브 `<dialog>`로 한 번 더 묻는다
  - **최근 측정 기록은 서버가 준다** (`GET /api/v1/me/audits`): 로그인하면 측정 요청 화면의 오른쪽 단 위에 내가 요청한 최근 20건을 표로 보여 준다(`RecentAudits`: 주소, 요청 시각, 두 점수, 측정 중·실패). 브라우저 저장(localStorage)은 기기마다 따로 쌓이고 로그아웃한 사람에게도 남아 쓰지 않았다. 공유 링크로 연 다른 사람의 측정은 요청한 사용자가 달라 들어오지 않는다
    - 기록이 있으면 예시 장부는 제목만 남기고 접는다(누르면 열린다). 기록이 없거나 받지 못했으면 예시를 펼쳐 둔다
    - 측정 중인 줄이 있는 동안만 리포트와 같은 간격으로 폴링한다. loader가 기록을 먼저 받아 예시가 그려졌다가 밀려 내려가지 않게 한다. 받아 둔 기록이 있으면 기다리지 않고 그것부터 그린 뒤 새로 받는다(응답이 느려도 화면 이동이 멈추지 않게). 받지 못해도 측정 요청은 할 수 있고 표 자리에서 다시 불러온다
    - 측정을 요청하면 기록을 무효로 표시해, 측정 요청 화면으로 돌아왔을 때 새 측정이 보이게 한다
    - 화면을 띄워 둔 사이 세션이 끝났으면, 기록 조회의 401은 로그인하지 않은 화면으로 바꾸고 지우기의 401은 로그인 화면으로 보낸다(로그인하면 측정 요청 화면으로 돌아온다). 지우기는 사용자가 누른 동작이라 이어서 할 수 있게 한다
    - 앞사람의 기록이 남지 않게, 내 정보 캐시가 바뀌면(로그아웃, 탈퇴, 401, 다른 탭에서 다른 계정으로 로그인한 뒤 다시 받은 경우) 사용자별 쿼리(`meta.perUser`)를 지운다(`features/auth/api/userScope.ts`). 기록은 로그인했을 때만 조회하는 컴포넌트가 읽는다. 다른 계정이라도 이름과 공급자가 같으면 구분하지 못하지만, 그때도 기록은 창으로 돌아올 때 다시 받는다
    - "지우기"는 서버가 받아들인 뒤에 줄을 뺀다. 먼저 빼고 실패하면 되돌리는 방식은 포커스를 이미 옮긴 뒤에 줄이 돌아와 어긋난다. 여러 줄을 연달아 지울 수 있어, 실패는 마지막 요청만이 아니라 실패한 줄마다 주소와 함께 알린다
- 세부 규칙은 `apps/web/CLAUDE.md`

### 4.7 LHR은 요청한 카테고리의 audit만 저장

- **결정**: worker가 LHR을 요청한 카테고리 기준으로 잘라 `audit.result`의 `lhr`에 담고, api는 `audit_lhr` 테이블의 jsonb 컬럼에 저장한다
- **고려한 선택지**
  - 점수만 저장: 가장 가볍지만 리포트에 보여줄 내용이 없고, KWCAG 매핑(6단계)에 필요한 위반 노드 정보가 남지 않는다
  - 원본 전체 저장: 나중에 무엇이든 꺼낼 수 있지만, 대부분이 성능 trace·스크린샷 같은 쓰지 않는 데이터라 측정당 수백 KB~수 MB가 된다
- **이유**: KWCAG 매핑과 리포트에 필요한 것은 audit별 결과와 `details`(위반 노드의 selector·snippet·explanation), 성능 지표 값이다
- **잘라낸 형식** (`apps/worker/src/lighthouse/to-result.ts`)
  ```jsonc
  {
    "lighthouseVersion", "fetchTime", "requestedUrl", "finalDisplayedUrl", "runWarnings",
    "categories": { "<카테고리>": { "id", "title", "score", "auditRefs" } }, // 요청한 카테고리만
    "categoryGroups": { ... },                                              // auditRefs가 참조하는 그룹만
    "audits": { "<audit id>": {                                             // auditRefs에 있는 것만
      "id", "title", "description", "score", "scoreDisplayMode",
      "numericValue", "numericUnit", "displayValue",                        // 지표 값 (예: LCP 2345.6 millisecond, "2.3 s")
      "metricSavings",                                                      // 고치면 줄일 수 있는 지표 양 (예: { "FCP": 1850, "LCP": 0 })
      "details"                                                             // hidden 그룹 audit은 뺀다
    } }
  }
  ```
- `metricSavings`는 지표 행과 그 지표를 늦춘 audit을 잇는 데 쓴다(4.10). Lighthouse 13은 지표의 auditRef에 `acronym`(FCP, LCP 등)만 두고 관련 audit 목록을 두지 않으므로, 각 audit의 `metricSavings` 키로 지표를 찾는다. 2026-12-11 이전에 저장한 측정에는 없다
- performance의 `hidden` 그룹 audit(`screenshot-thumbnails`, `final-screenshot`, `script-treemap-data`, `network-requests`, `main-thread-tasks`, `metrics` 등)은 `details`를 버리고 audit 정보만 남긴다. Lighthouse 리포트도 표로 보여 주지 않는 원자료(filmstrip·스크린샷 base64, 전체 요청 목록)라 그대로 두면 잘린 LHR의 절반 이상을 차지한다. 지표 값은 지표 audit의 `numericValue`에 있어 `metrics` details 없이도 남는다
- `disableFullPageScreenshot`으로 전체 페이지 스크린샷은 만들지 않는다
- **크기** (performance + accessibility, 2026-12 측정): example.com 71KB, ko.wikipedia 142KB, github.com 150KB, naver.com 221KB. hidden 그룹 details를 버리기 전에는 326~609KB였다. 접근성만 재면 40KB 안팎이다. 남은 큰 항목은 insight 표(`image-delivery-insight`, `third-parties-insight` 등)와 위반 노드가 많은 접근성 audit이다
- `audit.result` v1 스키마는 `lhr` 내용을 제약하지 않아 버전을 올리지 않았다. 이 형식을 스키마로 고정할 때는 v2를 만든다
- 점수는 추이 조회를 위해 `audit` 테이블에 카테고리별 컬럼으로 따로 둔다. `audit_lhr`를 분리한 것은 목록·추이 조회 때 큰 jsonb를 같이 읽지 않기 위해서다

### 4.8 측정 흐름 테스트

- **결정**: 테스트를 세 갈래로 나눈다. 단위(`test`), api와 실제 PostgreSQL·RabbitMQ(`integrationTest`, 테스트가 worker 역할), 실제 worker 컨테이너까지 띄운 전체 흐름(`e2eTest`)
- **이유**: api·worker 사이의 계약은 각자 테스트로 `packages/schema`에 맞추고(api는 Java JSON Schema 검증기, worker는 Ajv), Chrome과 Lighthouse까지 실제로 이어지는지는 E2E 하나로 확인한다. E2E는 worker 이미지 빌드와 Chrome 실행 때문에 느려서 따로 실행할 수 있게 분리했다
- E2E는 Testcontainers 네트워크 안의 nginx 컨테이너(접근성 위반을 넣은 페이지)를 측정한다. 사설망 주소라 SSRF 검사에 걸리므로, api(`lighttrace.url-policy.allowed-hosts`)와 worker(`URL_ALLOWED_HOSTS`) 모두 그 호스트 이름 `target-site`만 허용한다 (6절)

### 4.9 측정 재시도는 worker 안에서, DLQ는 처리하지 못한 메시지용

- **결정**: 측정이 실패하면 worker가 같은 작업 안에서 다시 실행하고, 3회 실패하면 마지막 원인 코드를 담은 FAILED 결과를 발행한다. 다시 실행해도 결과가 같은 실패(차단된 URL 등)는 바로 FAILED로 보낸다. `audit.dlq`는 형식이 잘못됐거나 처리 도중 소비자가 계속 죽은 메시지만 받고, api가 이를 소비해 측정을 FAILED로 바꾼다
- **고려한 선택지**
  - 브로커에서 재시도 (worker가 `nack(requeue=true)`, quorum queue의 delivery-limit을 넘으면 DLQ): 다른 worker가 재시도할 수 있지만, DLQ에는 요청 메시지만 남아 사용자에게 실패 원인을 보여줄 수 없다. 측정 실패는 대부분 대상 페이지 쪽 문제라 worker를 바꿔도 결과가 비슷하다
- **이유**: 실패 원인(`ERRORED_DOCUMENT_REQUEST`, `PAGE_HUNG` 등)이 리포트 화면까지 전달된다. delivery-limit은 그대로 두어 크래시가 반복되는 메시지가 무한히 재전달되지 않게 한다
- **에러 코드** (`audit.result`의 `error.code`, `audit.error_code`)
  - worker: Lighthouse `runtimeError` 코드 그대로, `TIMEOUT`(측정 1회 제한 시간 초과), `NO_RESULT`, `UNEXPECTED_ERROR`(Chrome 실행 실패 등), `BLOCKED_URL`(SSRF 검사에 걸림, 재시도 안 함), `DNS_FAILURE`(호스트를 해석하지 못함)
  - api: `MEASUREMENT_ABORTED`(요청이 `audit.dlq`로 감), `RESULT_REJECTED`(결과가 `audit.dlq`로 감), `PUBLISH_FAILED`(요청 발행 실패)
- `audit.result` v1 스키마의 status 설명에는 "FAILED는 재시도해도 소용없는 실패"라고 적혀 있지만, 이제 재시도를 마친 실패도 FAILED로 보낸다. 필드와 값의 형식은 그대로라 버전을 올리지 않았다 (`packages/schema/README.md`)

### 4.10 리포트 조회: 카테고리별 감점 장부와 상세 분리

- **결정**: `GET /api/v1/audits/{id}`는 저장된 LHR에서 카테고리별 리포트(`categories`)를 계산해 돌려주고, audit 하나의 위반 요소와 details 표는 `GET /api/v1/audits/{id}/lighthouse-audits/{lighthouseAuditId}`로 따로 조회한다. 계산은 `audit/service/LhrReport`
- **카테고리 리포트**: 점수, Lighthouse 카테고리 이름, 통과한 audit 수, 감점 내역(`deductions`), 감점 없는 개선 제안(`suggestions`), 성능 지표(`metrics`). 응답에는 `lighthouseVersion`도 담는다. 3단계의 평평한 `audits` 목록은 이것으로 바꿨다 (쓰는 곳이 없어 남겨 두지 않았다)
- **감점** = 100 × weight × (1 − score) ÷ 카테고리 weight 합계. weight는 LHR `categories.*.auditRefs` 값이다
  - Lighthouse 카테고리 점수는 weight 가중 평균이므로, 감점 합계와 점수를 더하면 100이 된다. Lighthouse가 카테고리 점수를 소수 둘째 자리로 반올림하므로 그만큼(0.5점 이내)은 어긋난다
  - notApplicable·manual·informative audit은 Lighthouse가 weight를 0으로 바꿔 저장하므로 LHR의 weight 합계를 그대로 분모로 쓴다
  - weight가 있는데 오류로 점수를 내지 못한 audit(`scoreDisplayMode: error`)은 감점을 null로 두고 맨 뒤에 놓는다. 이때는 Lighthouse도 카테고리 점수를 null로 낸다
  - api는 반올림하지 않은 감점을 돌려주고, 화면 표시용 반올림은 web이 한다. 감점을 소수 첫째 자리로 보여 줄 때 최대잔여법으로 나눠 감점 합계가 정확히 100 − 점수가 되게 한다. 장부의 모든 행에서 잔액이 앞 행 잔액 − 감점으로 맞아떨어지게 하기 위해서다 (`apps/web/src/features/audit/model/ledger.ts`)
    - 반올림한 감점 합계와 100 − 점수의 차이(Lighthouse 점수 반올림 탓, 0.5점 이내)를 옮겼으면 장부 아래에 몇 점을 옮겼는지 적는다. 예: 성능 56점인 측정에서 감점 합계 43.7을 44.0에 맞추느라 LCP 감점이 가중치(25)보다 큰 25.1로 보일 수 있다
    - 카테고리 점수가 null이면 맞출 합계가 없으므로 행마다 반올림만 하고 잔액은 비운다
- **감점 없는 개선 제안**: weight가 0이고 통과하지 못한 audit(성능 insight·진단 등). hidden 그룹은 뺀다
- **상세 분리**: 위반 요소는 audit당 100개를 넘기도 해서 목록 조회에 넣지 않고, 장부 행을 펼칠 때 audit 하나만 jsonb에서 꺼내 읽는다(`lhr -> 'audits' -> :id`)
  - `nodes`: details 표 한 행에서 처음 나오는 요소 값(`type: node`)의 selector·snippet·explanation·nodeLabel. `list` 안에 표와 나란히 놓인 요소 값(`lcp-breakdown-insight`의 LCP 요소)도 담는다. 감점 내역의 `nodeCount`도 이 수다
  - `tables`: 요소 열만 있는 표(접근성 audit)를 뺀 details 표. 칸은 값 종류(`type`)와 글자(`text`)·숫자(`number`)로 정규화한다. `list` 형식(insight)이면 안의 표를 모두 꺼낸다
- **성능 지표의 원인 audit** (`contributors`): 성능 지표(metrics 그룹) audit의 상세에만 담고, 나머지는 null이다. 지표 행을 펼치면 "이 지표를 무엇이 늦췄나"를 보여 주기 위해서다
  - 고르는 기준은 Lighthouse 리포트의 지표 필터와 같다: `metricSavings`에 그 지표의 `acronym` 키가 있고(값이 0이어도), 통과하지 않았고(informative는 통과/실패가 없어 넣는다), metrics·hidden 그룹이 아닌 audit
  - 순서는 그 지표를 줄일 수 있는 양(`savings`)이 큰 순, 같으면 점수가 낮은 순이다. Lighthouse 리포트는 점수를 먼저 보지만, 이 목록은 그 지표 하나를 무엇이 늦췄는지 보여 주는 곳이라 양을 먼저 본다. 양이 0인 항목은 Lighthouse가 관련은 있다고 봤지만 양을 추정하지 않은 것이다(LCP 요소가 든 `lcp-breakdown-insight` 등)
  - Speed Index는 어떤 audit의 `metricSavings`에도 키가 없어 목록이 늘 비어 있다
  - `recorded`: 저장된 LHR에 `metricSavings`가 하나라도 있는지. worker가 이를 남기기 전에 잰 측정이면 false이고, 화면은 다시 측정을 권한다
  - 원인을 고르려면 다른 audit의 `metricSavings`를 읽어야 한다. 이때도 LHR 전체를 애플리케이션으로 옮기지 않는다: 요청한 audit이 성능 지표일 때만 jsonb 쿼리가 성능 auditRefs와 audit마다 `details`·`description`을 뺀 요약을 함께 꺼낸다(`AuditLhrRepository.findLighthouseAudit`)
  - 원인 audit을 펼친 상세는 web이 그 audit의 상세 조회로 따로 불러온다. 펼침은 화면 안의 상태라 URL의 `open`은 지표 행까지만 가리킨다
- **Lighthouse 한국어 로케일**: worker가 `locale: 'ko'`로 실행해 audit 제목·설명·displayValue를 한국어로 받는다. 화면 언어가 한국어뿐이라 그대로 보여 줄 수 있고, 점수에는 영향이 없다. 접근성 audit 제목은 번역 대신 KWCAG 매핑에 직접 쓴 문구로 덮어 응답한다(감점 내역·개선 제안·audit 상세, 4.12). 설명(`description`)은 Lighthouse 것 그대로다. axe가 만드는 `explanation`은 영어로 남을 수 있다
  - Lighthouse가 만드는 다른 문구도 한국어가 된다: 측정 실패 시 `runtimeError.message`(FAILED 결과의 `error.message`로 사용자에게 그대로 나간다), `runWarnings`, 카테고리·그룹 이름
- **고려한 선택지**: 감점 계산을 web에서 LHR 원본으로 하는 방법은 LHR 전체(수백 KB)를 브라우저로 보내야 하고, 계산 규칙이 화면 코드에 묶인다

### 4.11 인증: GitHub·Google OAuth와 서버 세션

- **결정**: Spring Security OAuth2 Login(GitHub, Google)으로 로그인하고, 세션은 Spring Session JDBC로 PostgreSQL에 둔다. 브라우저는 `SESSION` 쿠키(HttpOnly, SameSite=Lax)만 가진다. 로그인은 마지막 요청 뒤 14일 동안 유지된다(`spring.session.timeout`). CSRF는 쿠키→헤더 방식(`csrf.spa()`: api가 내려 준 `XSRF-TOKEN` 쿠키 값을 web이 `X-XSRF-TOKEN` 헤더로 보낸다, `shared/api/client.ts`)이다. 쿠키가 아직 없으면 web이 `GET /api/v1/auth/csrf`로 먼저 받는다. 가입 화면은 따로 없고 첫 로그인이 가입이다. 설정은 `common/security/SecurityConfig`
- **고려한 선택지**
  - JWT(access + refresh)를 SPA가 보관: 서버가 상태를 안 가져도 되지만, localStorage에 두면 XSS에 노출되고 HttpOnly 쿠키에 두면 결국 CSRF 대비가 필요하다. 로그아웃·탈퇴를 바로 반영하려면 차단 목록이 필요하다. web과 api가 같은 출처(개발은 Vite 프록시)라 토큰을 들고 다닐 이유가 없다
  - 이메일 + 비밀번호: 로그인·가입 폼을 직접 만들어 접근성을 끝까지 통제할 수 있지만, 비밀번호 해시, 재설정·인증 메일(SMTP), 무차별 대입·크리덴셜 스터핑 방어가 따라온다
  - 외부 IdP(Keycloak, Auth0, Supabase Auth): 인증을 맡길 수 있지만 운영할 서비스가 하나 늘거나 외부 서비스에 묶이고, 로그인 화면의 모양과 접근성도 그쪽에 있다
  - 매직 링크·패스키: 비밀번호가 없지만 매직 링크는 메일 발송이, 패스키는 기기를 잃었을 때의 복구 수단이 따로 필요하다
  - 카카오·네이버: 국내 일반 사용자에겐 익숙하지만 사용자층이 개발자라 GitHub·Google로 충분하다. `app_user.provider`가 있어 나중에 공급자만 늘리면 된다(`LoginProvider`)
  - 세션 저장소로 Redis는 인프라가 하나 늘고, 메모리 세션은 재시작하면 모두 로그아웃된다
- **이유**: 사용자(국내 웹 개발자)는 대부분 GitHub 계정이 있고 Google이 나머지를 받는다. 비밀번호와 메일 인프라가 없다. 우리 로그인 화면은 링크 두 개라 인지 기능 테스트(WCAG 3.3.8)와 폼 오류 처리가 없다. 세션을 DB에 두면 재시작과 api 여러 대(7절 ShedLock)에서도 유지되고, 로그아웃·탈퇴가 바로 반영된다
- **한계**: GitHub·Google 쪽 로그인 화면의 접근성은 통제하지 못한다. 같은 사람이 두 공급자로 들어오면 사용자가 둘이 된다(계정 연결은 하지 않는다). 로컬에서 로그인하려면 OAuth App을 등록해야 한다(`docs/local-dev.md`)
- **저장하는 것**: `app_user`에 공급자, 공급자 쪽 고유 ID(GitHub 숫자 `id`, Google `sub`), 표시 이름만 둔다. Google은 `openid`·`email` 없이 `profile`만 요청한다. 공급자 access token은 세션에도 남기지 않는다(`DiscardingAuthorizedClientRepository`). 세션의 principal은 공급자 사용자 정보를 버리고 우리 사용자 ID와 이름만 담으며(`LoginUser`), principal 이름이 사용자 ID라서 사용자별 세션을 찾을 수 있다
- **로그인 흐름**: web이 `GET /api/v1/auth/login/{provider}?redirect=<web 경로>`로 이동 → api가 경로를 세션에 두고 `/oauth2/authorization/{provider}`로 → 공급자 → 콜백 `/login/oauth2/code/{provider}` → 처음이면 사용자를 만들고 세션에 둔 경로로 돌려보낸다. 실패하면 `/login?error=oauth`, 키가 없는 공급자면 `/login?error=unavailable`이고, 돌아갈 경로가 있으면 `&redirect=`로 붙여 그 화면에서 다시 로그인해도 처음 가려던 곳으로 돌아간다. 콜백도 web과 같은 출처로 받도록 Vite 프록시가 `/oauth2`·`/login/oauth2`를 api로 넘긴다
- **세션 쿠키** (`SessionCookieConfig`)
  - Spring Session은 세션이 새로 생기거나 ID가 바뀔 때만 쿠키를 쓴다. 서버 쪽 만료는 요청마다 다시 세는데 쿠키의 Max-Age는 로그인 시점부터 세어, 매일 써도 14일째에 로그아웃된다. 그래서 세션이 있는 요청마다 쿠키를 다시 쓴다
  - 쿠키 속성은 `DefaultCookieSerializerCustomizer`로 정하고 Max-Age는 세션 만료와 같게 둔다. Spring Boot는 `server.servlet.session.cookie.*`를 내장 서버로 뜰 때만 옮기고, MockMvc 테스트에서는 서블릿 컨텍스트 설정을 써서 실행 환경마다 쿠키가 달라지기 때문이다
- **api의 응답 규칙**: 미인증은 로그인 페이지로 보내지 않고 401 ProblemDetail, CSRF 실패는 403 ProblemDetail이다. 로그인하지 않은 요청은 세션을 만들지 않는다(미인증 요청을 저장하는 RequestCache를 끈다). 예외는 로그인 시작이다: 돌아갈 경로와 OAuth 인가 요청을 세션에 두는데, 이 세션은 유휴 만료를 10분으로 두고 로그인에 성공하면 14일로 되돌린다(`LoginAttempts`). 공급자 화면에서 취소한 세션이 14일씩 쌓이지 않게 하기 위해서다
- **로그인 중 DB 오류**: 사용자를 저장하지 못하면 OAuth 콜백이 500으로 끝나지 않도록 로그인 실패로 바꿔 `/login?error=oauth`로 보낸다. 처음 로그인하는 사람이 두 탭에서 동시에 들어와 고유 키가 겹치면 한 번 더 시도한다
- **공개 범위**: 리포트 조회(`GET /api/v1/audits/**`)는 공유 링크라 로그인 없이 연다. 응답에 주인 정보는 없다. 측정 요청은 로그인한 사용자만 할 수 있다(로그인하지 않았으면 401). 그 밖의 경로는 기본으로 로그인이 필요하고, 공개할 경로는 `SecurityConfig`에 직접 적는다
- **측정과 사용자**: `audit.user_id`(null 가능, `on delete set null`)가 요청한 사용자다. 측정 요청이 로그인 필수가 되기 전(계정 단계 이전)의 측정과 탈퇴한 사용자의 측정은 null이다
- **측정 기록**(`/api/v1/me/audits`): 내가 요청한 최근 20건을 요청 시각의 역순으로 돌려준다. 페이지 넘김은 없다. 지우기(`DELETE /{id}`)는 내 기록에서만 빼고(`audit.history_removed_at`) 측정은 남긴다. 이미 공유한 리포트 링크가 깨지지 않게 하기 위해서다. 남의 측정은 없는 측정과 같은 404다
  - `history_removed_at`은 엔티티를 읽어 저장하지 않고 그 컬럼만 update한다. JPA는 저장할 때 모든 컬럼을 쓰므로, 측정 중인 기록을 지우는 사이 결과가 도착하면 완료된 측정을 PENDING으로 되돌릴 수 있다
- **탈퇴**(`DELETE /api/v1/me`): 그 사용자의 세션을 모두 지운 뒤 사용자를 지우고, 그 사이 다른 기기에서 로그인해 생긴 세션이 있을 수 있어 세션을 한 번 더 지운다. 측정은 주인 없는 측정으로 남아 리포트 링크가 계속 열린다. 측정까지 지울지는 정하지 않았다
- **키가 없을 때**: 공급자 키(`GITHUB_CLIENT_ID` 등)가 없어도 api는 뜨고 그 공급자로만 로그인할 수 없다. `GET /api/v1/auth/providers`가 로그인할 수 있는 공급자를 알려 준다. Spring Boot 기본 OAuth 설정은 등록이 없으면 저장소를 만들지 않고 빈 키를 주면 뜨지 않아, 저장소(`LoginClients`)를 직접 만든다

### 4.12 KWCAG 매핑

- **결정**: KWCAG 2.2 검사항목 목록과 Lighthouse 접근성 audit 매핑을 `packages/kwcag`의 JSON 파일로 둔다. api가 리포트를 조회할 때 저장된 LHR에 매핑을 적용해 검사항목별 결과를 계산한다. 출처·판단 기준·고치는 법은 `packages/kwcag/README.md`
- **기준 문서**: 국립전파연구원이 공개한 KS X OT0003:2022 원문(2022-12-28 개정). 검사항목 이름과 요구 문장을 원문 그대로 옮기고, 번호도 원문(5.1.1~8.2.1)을 쓴다. 원문에는 WCAG 성공기준과의 대응표가 없어 매핑은 우리가 판단한 것이고, 매핑마다 근거(axe 규칙의 WCAG 태그 또는 KWCAG 해설 문장)를 남긴다
- **두 단계 관계**: `violation`은 audit이 실패하면 검사항목 위반으로 세고, `related`(best-practice·experimental·AAA 규칙, Lighthouse manual audit)는 확인을 권할 뿐 위반으로 세지 않는다. KWCAG 해설이 다루는 best-practice(건너뛰기 링크 등)를 버리지 않으면서, 검사항목 위반을 부풀리지 않기 위해서다. 고려한 "WCAG 태그가 있는 것만 잇기"는 단순하지만 해설이 명시한 단서를 잃고, "관련되면 모두 위반"은 heading-order 실패를 6.4.2 위반으로 세는 식으로 과장한다
- **데이터 위치** (9절의 열린 질문)
  - 고려한 선택지
    - Java 코드(enum·Map): 타입 검사가 되지만 판단과 문구가 코드에 섞여 검토하기 어렵다
    - DB 테이블(Flyway): 배포 없이 바꿀 수 있지만 관리 화면이 없으면 결국 마이그레이션으로 고치고, 테스트에 DB가 필요하다
    - api 리소스 JSON: 가장 단순하지만, Lighthouse 변경 감지가 Lighthouse가 설치된 worker에서 이 파일을 읽어야 해 api 안에 두기 어색하다
  - 이유: 매핑 판단은 PR의 JSON diff로 검토하고, worker 테스트(설치된 Lighthouse와 비교)와 api가 같은 파일을 읽게 한다. `packages/schema`와 같은 방식이다
  - api는 Gradle `processResources`가 `packages/kwcag/data`를 리소스 `kwcag/`로 복사한 것을 뜰 때 한 번 읽는다(`kwcag/KwcagCatalog`). 매핑이 없는 검사항목을 가리키거나 판이 맞지 않으면 api가 뜨지 않는다. JSON Schema 검사는 `packages/kwcag` 테스트가 맡고, api는 자기가 기대는 것(ID 참조, 관계 값, 제목, 이유)만 확인한다
- **조회할 때 계산**: 감점 장부(4.10)처럼 저장된 LHR에서 조회할 때 계산한다. 큐 메시지와 DB는 바꾸지 않고, 매핑을 고치면 이미 저장된 측정에도 바로 적용된다. 그래서 지난 리포트의 KWCAG 결과가 매핑 판에 따라 바뀔 수 있어, 리포트에 매핑 판(`revision`)을 적는다. 고려한 "저장할 때 붙이기"는 지난 리포트가 그대로 남지만, 기존 측정을 채워 넣어야 하고 매핑을 고칠 때마다 다시 계산해야 한다. 7단계 추이에서 측정이 많아져 비용이 문제가 되면 그때 캐시를 본다
- **조회 응답** (`audit/service/KwcagReport`, `GET /api/v1/audits/{id}`의 `kwcag`)
  - 측정의 접근성 auditRefs에 있는 audit만 본다. 측정에 접근성 카테고리가 없으면 `kwcag`는 null이다
  - 검사항목 33개를 원문 순서(원칙 → 지침 → 검사항목)로 모두 돌려주고, 검사항목마다 이 측정에 있는 이은 audit(직접 쓴 제목, 관계, 근거, 결과, 위반 요소 수, 감점)과 상태를 담는다. 감점은 감점 장부(4.10)와 같은 값을 옮긴다
  - audit 결과(`outcome`)는 `scoreDisplayMode`와 점수로 정한다: FAILED, ERROR, PASSED, NOT_APPLICABLE, MANUAL, INFORMATIVE. 점수를 내야 하는 audit인데 점수가 없으면 ERROR다. details가 저장되지 않은 audit(hidden 그룹은 worker가 버린다, 해당 없음·오류)은 위반 요소 수가 null(알 수 없음)이다. 감점 장부의 `nodeCount`는 같은 경우 0이라, 화면은 KWCAG 쪽 값을 믿는다
  - 검사항목 상태는 다음 순서로 처음 맞는 것이다. 위반 관계 audit이 실패하면 VIOLATION, 위반 관계 audit에 오류가 있으면 ERROR, 참고 관계 audit만 실패하면 REVIEW, 하나라도 통과하면 NO_ISSUE_FOUND, 모두 해당 요소가 없으면 NOT_APPLICABLE, 통과·실패를 내는 audit이 없으면(manual만 이어진 경우 포함) NOT_CHECKED. ERROR를 REVIEW보다 앞에 둔 것은, 위반을 정하는 audit을 판정하지 못했으면 "발견 없음"이나 "확인 권장"만으로 적을 수 없어서다. 참고 관계 audit은 실패해도 위반이 아니므로 그 오류는 상태를 정하지 않는다(그 audit의 결과에는 ERROR로 남는다). manual·informative audit도 상태에 영향을 주지 않는다
  - 이은 검사항목이 없는 접근성 audit은 `unmappedAudits`에 사유와 함께 모은다: `NO_KWCAG_ITEM`(매핑이 대응 검사항목 없다고 판단, note에 이유), `NOT_IN_MAPPING`(매핑에 없는 audit, Lighthouse 제목을 쓴다). 결과와 관계없이 모두 담고, 화면이 무엇을 보여 줄지 정한다
  - 판 정보: KWCAG 판(`standard`), 매핑 판(`mapping.revision`, 확인한 Lighthouse·axe-core 버전), 측정의 Lighthouse 메이저가 매핑과 같은지(`lighthouseMajorMatches`)
  - 접근성 카테고리의 감점 내역·개선 제안과 audit 상세에는 `kwcag`(이은 검사항목과 관계, 없으면 사유)를 붙이고 제목을 직접 쓴 것으로 바꾼다. 성능 audit은 `kwcag`가 null이고 제목도 Lighthouse 것이다. audit 상세는 LHR 전체를 읽지 않으므로, jsonb 쿼리가 그 audit이 접근성 auditRefs에 있는지를 함께 꺼낸다(`AuditLhrRepository.findLighthouseAudit`)
  - 고려한 선택지: 검사항목 결과만 내려 주고 audit 목록은 web이 장부 데이터와 합치는 방법은 응답이 작지만, 매핑에 없는 audit의 구분과 상태 규칙이 화면 코드로 옮겨 간다
- **직접 쓴 audit 제목**: 접근성 audit 제목은 Lighthouse 한국어 번역 대신 매핑의 `title`을 쓴다(4.10의 한국어 로케일 문단). 번역에 오역과 용어 혼용이 있고, 통과·실패마다 문장이 달라서다. 통과·실패에 관계없이 규칙 형태 하나로 쓴다. 설명은 Lighthouse 것을 둔다(자세히 알아보기 링크). 성능 audit은 덮지 않는다
- **자동 검사의 한계를 드러낸다**: 통과·실패를 내는 axe audit이 이어진 검사항목은 관계(위반·참고)와 관계없이 세어 33개 중 16개이고, 그것도 일부만 확인한다(예: 5.1.1은 대체 텍스트가 있는지만 본다). 이 가운데 6.1.2는 참고(`tabindex`)로만 이어져 있어, 실패해도 위반이 아니라 확인 권장이다. 위반이 없는 검사항목은 "위반 0건"이 아니라 "자동 검사에서 발견 없음"으로 적는다. 화면은 33개를 모두 보여 주고 검사항목마다 자동 검사가 확인하는 범위(`automatedScope`)를 적으며, "준수·통과·인증"이라는 말을 쓰지 않는다
- **Lighthouse 변경 감지**: 매핑에 확인한 Lighthouse·axe-core 버전과 audit마다 axe 태그 스냅샷을 둔다. worker의 `test/kwcag-mapping.test.ts`가 설치된 Lighthouse의 접근성 auditRef와 axe 태그를 이 스냅샷과 비교해, Lighthouse를 올리는 PR에서 audit이 늘거나 줄거나 태그가 바뀌면 실패한다. 조회할 때도 매핑에 없는 audit은 따로 모아 보여 준다
- **매핑하지 않는 audit**: 감점은 있지만 KWCAG 2.2에 대응 검사항목이 없는 audit(`meta-viewport`, `valid-lang`, `autocomplete-valid` 등)은 `items: []`와 이유를 적어 둔다. 매핑에 아예 없는 audit(Lighthouse가 바뀐 경우)과 구분한다

### 4.13 CI

- **결정**: GitHub Actions 워크플로 하나(`.github/workflows/ci.yml`)로 `develop`·`main` 대상 PR과 두 브랜치 푸시에서 job 5개를 동시에 돌린다. 배포(CD)는 배포 환경을 정하는 8단계에서 붙인다

  | job        | 내용                                                                   |
  | ---------- | ---------------------------------------------------------------------- |
  | `node`     | 포맷, lint, API 타입이 커밋본과 같은지, 타입 검사, 단위 테스트, 빌드   |
  | `web-e2e`  | Playwright + axe. 실패하면 trace를 7일 보관한다                        |
  | `api`      | `test`(`openapi.json`이 최신인지 포함)와 `integrationTest`             |
  | `flow-e2e` | worker 이미지 빌드와 `e2eTest`(4.8)                                    |
  | `secrets`  | gitleaks로 이력 전체의 비밀값 검사                                     |

- **`flow-e2e`도 PR마다 돌린다**: api와 worker가 실제로 이어지는지 보는 검사는 이것뿐이고, 공개 레포라 GitHub 기본 러너가 무료다. 고려한 "머지 후나 밤에만"은 PR이 빨리 끝나지만 깨진 흐름이 develop에 들어간 뒤에야 드러난다
- **경로 필터를 두지 않는다**: `packages/*`와 `openapi.json`을 여러 앱이 함께 써서, 바뀐 폴더만 검사하면 필요한 검사가 빠질 수 있다
- **Turborepo를 쓰지 않는다**: 의존성 설치를 빼면 Node 검사가 다 합쳐 1분이 안 돼 결과 캐시로 줄일 시간이 거의 없다
- **비밀값을 CI에서도 검사한다**: 로컬 pre-commit 훅은 gitleaks가 설치되지 않았으면 안내만 하고 통과한다
- **액션은 커밋 SHA로 고정한다**: 태그는 다른 커밋으로 옮겨질 수 있다. Dependabot(`.github/dependabot.yml`)이 액션과 npm·Gradle 의존성의 새 버전을 매주 PR로 올린다. Spring Boot의 마이너·메이저는 springdoc과 맞춰야 해서 직접 올리고, `secrets`의 gitleaks 이미지(digest로 고정)도 Dependabot이 보지 않아 직접 올린다. worker의 베이스 이미지는 `node:22-bookworm-slim` 태그라 빌드할 때 Node 22의 최신 패치를 받는다. Lighthouse는 점수와 KWCAG 매핑(4.12)을 함께 확인해야 해서 다른 업데이트와 묶지 않는다

## 5. 측정 신뢰성

- **점수 편차**: 같은 페이지도 실행마다 성능 점수가 흔들린다. performance를 요청하면 같은 설정으로 3회(worker `AUDIT_RUNS`) 측정해 중앙값을 저장한다. 접근성만 요청하면 점수가 실행마다 거의 같아 1회만 잰다
  - **중앙값 = 성능 점수가 가운데인 실행**: 그 실행 하나의 점수와 LHR을 함께 저장한다. 카테고리별로 따로 중앙값을 내면 점수와 리포트 내용(LHR)이 서로 다른 실행에서 와 어긋나기 때문이다 (`apps/worker/src/lighthouse/median-run.ts`)
  - 성능 점수를 내지 못한 실행(null)은 가장 낮은 것으로 보고, 실행 수가 짝수면 가운데 둘 중 낮은 쪽을 고른다
  - 실행마다 Chrome을 새로 띄운다. 실패는 작업 전체에서 3회까지 허용하고(4.9), 성공 실행이 3개 모이면 끝난다. 최악의 경우 (3+2)회 × 제한 시간 120초로 10분 걸리며, RabbitMQ의 기본 consumer timeout(30분) 안이다
- **동시 실행 금지**: Chrome을 동시에 여러 개 띄우면 서로 CPU를 빼앗아 점수가 왜곡된다. 워커 프로세스당 측정 하나만 실행하고, 처리량은 워커 수로 늘린다
- **타임아웃**: 측정마다 타임아웃을 걸고, 초과 시 Chrome 프로세스를 확실히 종료한다
- **중복 전달**: 큐는 최소 한 번 전달이므로 같은 결과가 두 번 올 수 있다. api는 `jobId`로 중복을 무시한다

## 6. 보안

- **SSRF 방어**: 사용자가 입력한 URL을 서버가 여는 구조이므로 다음을 차단한다
  - http/https 이외의 스킴
  - `localhost`, `*.localhost`
  - 호스트가 해석되는 주소 중 하나라도 다음 대역이면 차단: `0.0.0.0/8`, `127.0.0.0/8`, 사설 대역(`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), 링크 로컬(`169.254.0.0/16`, 클라우드 메타데이터 주소 포함), 멀티캐스트, `::`, `::1`, `fc00::/7`, `fe80::/10`. IPv4-mapped IPv6(`::ffff:a.b.c.d`)는 IPv4 기준으로 검사한다
  - 리다이렉트 후 최종 주소가 위에 해당하는 경우
- **검사 위치**
  - api: 저장 전, `CreateAuditRequest.url`의 `@PublicUrl`(`common/url/PublicUrlPolicy`). 막히면 400(`errors.url`), 해석되지 않는 호스트도 400이다
  - worker: 측정마다 실행 직전에 요청 주소를, 실행 후에 `mainDocumentUrl`(리다이렉트 후 주소)을 검사한다(`src/url/url-guard.ts`). 막히면 LHR을 버리고 `BLOCKED_URL` FAILED 결과를 재시도 없이 보낸다
  - 두 구현은 같은 케이스 목록으로 테스트한다 (`PublicUrlPolicyTests`, `url-guard.test.ts`)
- **허용 목록**: api `lighttrace.url-policy.allowed-hosts`, worker `URL_ALLOWED_HOSTS`(쉼표 구분)에 있는 호스트 이름은 검사를 건너뛴다. 기본값은 비어 있고, E2E처럼 사설망 대상을 측정해야 하는 테스트에서만 쓴다. 로컬에서 내 컴퓨터의 사이트를 재 보려면 양쪽에 그 호스트를 넣는다
- **한계**: 애플리케이션 수준의 검사라 다음은 막지 못한다. 8단계(배포)에서 worker의 송신 트래픽을 네트워크 정책으로 막아 보완한다
  - 리다이렉트 후 검사는 사후 검사다. 내부 주소로 가는 요청은 이미 나갔고, 결과(페이지 내용)만 버린다
  - 페이지가 불러오는 하위 리소스(이미지, 스크립트 등)의 주소는 검사하지 않는다
  - 검사와 Chrome의 접속 사이에 DNS 응답이 바뀌는 경우(DNS rebinding)
- **로그인** (4.11)
  - 로그인 뒤 돌아갈 경로는 같은 출처의 경로(`/`로 시작하고 `//`·`\`·제어 문자가 없는 것)만 받아 열린 리다이렉트를 막는다(`LoginRedirect`)
  - 상태를 바꾸는 요청에는 CSRF 토큰이 필요하다. 세션 쿠키는 SameSite=Lax이고, 배포(8단계)에서는 HTTPS 뒤라 Secure가 붙어야 한다(프록시 헤더 설정과 함께 확인)

## 7. 정기 측정

- api의 `@Scheduled`가 측정 시점이 된 대상을 찾아 작업을 발행한다
- api 인스턴스가 여러 개일 때 중복 발행을 막기 위해 ShedLock을 사용한다

## 8. 개발 단계

1. 인프라 + 메시지 스키마: docker-compose, `packages/schema`
2. 최소 흐름: URL 하나 → 측정 1회 → DB 저장 → 조회 API
3. 안정성: 3회 측정 중앙값, 타임아웃, DLQ, 멱등 처리, SSRF 차단
   - 2단계에서 최소한으로 넣은 것: 측정 타임아웃 + Chrome 종료, `jobId` 기준 멱등 저장(행 잠금 후 PENDING이 아니면 무시)
   - 끝난 것
     - worker 안의 재시도와 FAILED 결과 발행, DLX·`audit.dlq`와 api의 DLQ 소비, 요청 발행 확인과 실패 시 FAILED 처리 (4.9)
     - SSRF 차단(api 저장 전, worker 측정 전·리다이렉트 후)과 E2E용 허용 목록 (6절)
     - performance 측정 추가와 3회 측정 중앙값, 성능 지표 값 저장과 hidden 그룹 details 제외 (4.7, 5절)
   - 다음 단계로 넘긴 것
     - 브로커가 메시지를 잃는 경우처럼 위 경로로 잡히지 않는 PENDING은 남는다. 오래된 PENDING 정리는 `@Scheduled`·ShedLock이 들어오는 7단계에서 한다
     - ~~조회 응답의 실패 audit 목록을 카테고리별로 나누기~~ → 4단계에서 카테고리별 감점 내역으로 바꿨다 (4.10)
4. 프론트엔드: 측정 요청 화면, 결과 리포트 화면
   - 끝난 것
     - 리포트 조회 확장: 카테고리별 감점 내역·개선 제안·성능 지표, Lighthouse 버전, audit별 위반 요소 상세 조회, Lighthouse 한국어 로케일 (4.10)
     - web 스캐폴딩: Vite + React + TanStack Router/Query + Tailwind, OpenAPI 타입 생성과 required·nullable 표시, Vitest·Playwright(axe) 테스트 구성 (4.6)
     - 결과 리포트 화면: 카테고리별 점수와 감점 장부(최대잔여법 반올림), 펼친 행의 위반 요소·details 표, 측정 중·실패·감점 없음 상태, J/K 이동, 상단 바의 측정 요청과 실패 시 다시 측정 (4.6, 4.10)
     - 성능 지표 행의 원인: worker가 `metricSavings`를 남기고, 지표 상세에 그 지표를 늦춘 audit 목록과 LCP 요소를 담아 펼친 행 안에서 연다 (4.7, 4.10)
     - 측정 요청 화면: 주소 입력과 예시 장부 두 단, 이 화면에서 상단 바 입력 숨김 (4.6)
   - 다음 단계로 넘긴 것
     - ~~최근 측정 기록~~ → 5단계에서 서버 목록과 함께 붙였다 (4.6, 4.11)
5. 계정: GitHub·Google 로그인, 측정과 사용자 연결, 최근 측정 기록, 탈퇴 (4.11)
   - 끝난 것
     - api 로그인·세션·CSRF, user 도메인, `/api/v1/me`(조회·탈퇴), 로그아웃, 측정에 요청한 사용자 기록, web CSRF 헤더
     - web 로그인 화면·계정 화면·상단 바 계정 링크, 로그인하지 않은 측정 요청과 다시 측정, 측정 요청을 로그인 필수로 바꾸기 (4.6)
     - 최근 측정 기록: `/api/v1/me/audits`(최근 20건, 기록에서 지우기)와 측정 요청 화면의 표 (4.6, 4.11)
   - 하지 않는 것: 로그인 전 측정을 기록에 붙이기, 비공개 리포트, 계정 연결, 측정 요청 횟수 제한(8단계에서 다시 본다), 이용약관·개인정보 처리방침 화면(공개 전, 8단계)
6. KWCAG 매핑: Lighthouse 접근성 항목 → KWCAG 검사항목 (4.12)
   - 끝난 것
     - KWCAG 2.2 검사항목 목록과 Lighthouse 13 접근성 audit 매핑(`packages/kwcag`), 직접 쓴 audit 제목, Lighthouse 변경 감지 테스트
     - api: 조회할 때 검사항목 33개의 상태와 이은 audit, 매핑하지 않은 audit, 판 정보 계산. 장부 행과 audit 상세의 검사항목, 직접 쓴 제목으로 응답
     - web: 장부의 KWCAG 열, 검사항목 33개 탭(상태 요약, 판 정보, 펼친 검사항목의 이은 audit과 위반 요소), 점수 칸의 위반 수와 자동 검사의 한계 (4.6)
   - 하지 않는 것: 사람이 직접 점검하는 항목의 체크리스트 입력·저장, KWCAG 준수 인증처럼 보이는 표현
7. 정기 측정: 스케줄링, 점수 추이 화면
8. 배포

## 9. 열린 질문

- ~~LHR 원본을 전부 저장할지, 필요한 필드만 저장할지~~ → 요청한 카테고리의 audit만 저장 (4.7). 성능 측정은 지표 값(`numericValue`)과 리포트에 보이는 audit의 details만 남기고 trace·filmstrip은 저장하지 않는다
- 측정 조건(실행 횟수, Lighthouse 버전·설정)을 측정마다 기록할지. 지금은 실행 횟수(`AUDIT_RUNS`)가 결과 메시지에 없어 리포트의 "3회 측정 중앙값" 문구를 고정값으로 보여 준다. 원칙 "설정이 다른 측정을 같은 추이선에 섞지 않는다"를 지키려면 7단계 추이 전에 `audit.result` v2로 담는다
- ~~KWCAG 매핑 데이터를 코드에 둘지, DB나 별도 JSON 파일로 관리할지~~ → `packages/kwcag`의 JSON 파일, 조회할 때 적용 (4.12)
- 배포 환경 (클라우드 선택, 워커를 어디서 몇 개 돌릴지)
- ~~사용자 인증 방식~~ → GitHub·Google OAuth와 서버 세션 (4.11)
