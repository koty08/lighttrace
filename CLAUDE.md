# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

# LightTrace

웹사이트의 성능·접근성을 Lighthouse로 정기 측정하고, 점수 추이를 추적하며,
접근성 결과를 한국형 웹 콘텐츠 접근성 지침(KWCAG) 기준으로 풀어서 보여주는 서비스.

설계 결정과 그 이유는 @docs/architecture.md

## 구조

- `apps/api` — Spring Boot (Java 21). 사용자, 측정 대상, 스케줄, 결과 저장/조회 API. 세부 규칙은 `apps/api/CLAUDE.md`
- `apps/worker` — Node (TypeScript). Lighthouse 측정 전용 워커. API 서버와 별도 프로세스로 실행. 세부 규칙은 `.claude/rules/worker.md`
- `apps/web` — React (TypeScript). 측정 요청, 리포트, 점수 추이 화면. 세부 규칙은 `apps/web/CLAUDE.md`
- `packages/schema` — api와 worker가 주고받는 큐 메시지의 JSON Schema. 두 앱 사이의 유일한 계약. 버전 규칙은 `packages/schema/README.md`
- `infra/docker-compose.yml` — RabbitMQ, PostgreSQL. 큐·exchange·DLX는 여기서 선언하지 않고 api의 AMQP 설정에서만 선언한다
- `docs` — 설계 문서. `architecture.md`에 구조와 기술 결정(선택지와 이유)을 기록한다

pnpm workspace는 `apps/*`, `packages/*`다. `apps/api`는 Gradle 프로젝트라 workspace 패키지가 아니고, ESLint·Prettier 대상에서도 빠져 있다.

### 현재 진행 상태

`docs/architecture.md` 8절의 1단계(인프라 + 메시지 스키마)까지 끝났다. api는 Actuator 헬스체크만 있는 뼈대이고(JPA·Flyway·AMQP 의존성 아직 없음), worker는 프로세스 수명 주기만 있으며, web은 스캐폴딩 전이다. `apps/api/CLAUDE.md`와 `apps/web/CLAUDE.md`의 패키지·폴더 구조는 앞으로 만들 목표 구조이니, 파일이 이미 있다고 가정하지 말고 확인한다.

## 측정 흐름

1. api가 `audit.request` 큐에 측정 작업을 발행한다
2. worker가 작업을 꺼내 Lighthouse를 실행하고 `audit.result` 큐로 결과를 발행한다
3. api가 결과를 받아 PostgreSQL에 저장한다
4. 3회 실패한 작업은 `audit.dlq`로 이동한다

## 명령어

- 인프라 실행: `docker compose -f infra/docker-compose.yml up -d` (또는 `pnpm infra:up`). RabbitMQ 관리 UI는 http://localhost:15672
- Node 패키지(루트에서, pnpm workspace): `pnpm install`, `pnpm test`, `pnpm lint`, `pnpm typecheck`, `pnpm build`
  - 패키지 하나만: `pnpm --filter @lighttrace/schema test`, `pnpm --filter @lighttrace/worker dev`
  - 테스트 하나만 (Vitest): `pnpm --filter @lighttrace/schema exec vitest run -t "accepts basic"`
  - 포맷: `pnpm format:check`, `pnpm format`
- api (apps/api에서): `./gradlew build`, `./gradlew test`, `./gradlew bootRun`. 헬스체크는 `GET /actuator/health`
  - 테스트 하나만: `./gradlew test --tests HealthEndpointTests` (메서드까지: `--tests 'HealthEndpointTests.healthReturnsUp'`)
  - 통합 테스트: `./gradlew integrationTest` (Docker 필요). `@Tag("integration")`이 붙은 테스트만 실행하며, `test`는 이 태그를 제외한다. `./gradlew build`(`check`)는 둘 다 실행한다
  - Windows PowerShell에서는 `.\gradlew.bat`
- web 명령은 스캐폴딩 후 추가한다
- git pre-commit 훅: lefthook(`lefthook.yml`, 스크립트는 `scripts/git-hooks/`)이고 `pnpm install` 때 설치된다. 금지 파일(`.env*`, `*.pem`, `*.key`, `application-local.*`)과 5MB 초과 파일을 막고, gitleaks로 비밀값을 검사하며(설치 안 됐으면 안내만 출력), 스테이징된 ts/tsx에 Prettier 검사와 ESLint를 돌린다. 커밋 없이 실행: `pnpm exec lefthook run pre-commit`

TypeScript는 ESM + `module: NodeNext` + `verbatimModuleSyntax`라서, 상대 경로 import에 `.js` 확장자를 붙이고 타입만 가져올 때는 `import type`을 쓴다.

## 항상 지킬 것

- 큐 메시지 형식을 바꿀 때는 `packages/schema`를 먼저 수정하고 메시지의 `version`을 올린다. 기존 `*.v1.schema.json`은 고치지 않고 `*.v2.schema.json`을 새로 만들며(`package.json` `exports`에도 추가), `examples/<메시지>/valid`·`invalid` 예시를 함께 추가한다
- 측정 결과 저장은 `jobId` 기준으로 멱등 처리한다 (같은 메시지가 두 번 올 수 있음)
- 설계를 바꾸는 결정을 하면 `docs/architecture.md`도 함께 수정한다
