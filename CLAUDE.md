# LightTrace

웹사이트의 성능·접근성을 Lighthouse로 정기 측정하고, 점수 추이를 추적하며,
접근성 결과를 한국형 웹 콘텐츠 접근성 지침(KWCAG) 기준으로 풀어서 보여주는 서비스.

설계 결정과 그 이유는 @docs/architecture.md

## 구조

- `apps/api` — Spring Boot (Java 21). 사용자, 측정 대상, 스케줄, 결과 저장/조회 API. 세부 규칙은 `apps/api/CLAUDE.md`
- `apps/worker` — Node (TypeScript). Lighthouse 측정 전용 워커. API 서버와 별도 프로세스로 실행
- `apps/web` — React (TypeScript). 측정 요청, 리포트, 점수 추이 화면. 세부 규칙은 `apps/web/CLAUDE.md`
- `packages/schema` — api와 worker가 주고받는 큐 메시지의 JSON Schema. 두 앱 사이의 유일한 계약
- `infra/docker-compose.yml` — RabbitMQ, PostgreSQL
- `docs` — 설계 문서. `architecture.md`에 구조와 기술 결정(선택지와 이유)을 기록한다

## 측정 흐름

1. api가 `audit.request` 큐에 측정 작업을 발행한다
2. worker가 작업을 꺼내 Lighthouse를 실행하고 `audit.result` 큐로 결과를 발행한다
3. api가 결과를 받아 PostgreSQL에 저장한다
4. 3회 실패한 작업은 `audit.dlq`로 이동한다

## 명령어

- 인프라 실행: `docker compose -f infra/docker-compose.yml up -d` (또는 `pnpm infra:up`). RabbitMQ 관리 UI는 http://localhost:15672
- Node 패키지(루트에서, pnpm workspace): `pnpm install`, `pnpm test`, `pnpm lint`, `pnpm typecheck`, `pnpm build`
  - 패키지 하나만: `pnpm --filter @lighttrace/schema test`, `pnpm --filter @lighttrace/worker dev`
- api (apps/api에서): `./gradlew build`, `./gradlew test`, `./gradlew bootRun`. 헬스체크는 `GET /actuator/health`
- web 명령은 스캐폴딩 후 추가한다

## 항상 지킬 것

- 큐 메시지 형식을 바꿀 때는 `packages/schema`를 먼저 수정하고 메시지의 `version`을 올린다
- 측정 결과 저장은 `jobId` 기준으로 멱등 처리한다 (같은 메시지가 두 번 올 수 있음)
- 설계를 바꾸는 결정을 하면 `docs/architecture.md`도 함께 수정한다
- 작업을 마치기 전에 해당 앱의 테스트를 실행해서 통과를 확인한다
