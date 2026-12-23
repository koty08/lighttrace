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
- `packages/kwcag` — KWCAG 2.2 검사항목 목록과 Lighthouse 접근성 audit 매핑(JSON). 출처·매핑 기준·Lighthouse를 올릴 때의 절차는 `packages/kwcag/README.md`
- `infra/docker-compose.yml` — RabbitMQ, PostgreSQL. 큐·exchange·DLX는 여기서 선언하지 않고 api의 AMQP 설정에서만 선언한다
- `docs` — 설계 문서. `architecture.md`에 구조와 기술 결정(선택지와 이유)을 기록한다

pnpm workspace는 `apps/*`, `packages/*`다. `apps/api`는 Gradle 프로젝트라 workspace 패키지가 아니고, ESLint·Prettier 대상에서도 빠져 있다.

### 현재 진행 상태

`docs/architecture.md` 8절의 6단계(KWCAG 매핑, 4.12)까지 끝났고 다음은 7단계(정기 측정과 점수 추이)다. KWCAG는 매핑 데이터(`packages/kwcag`), Lighthouse 변경 감지 테스트(worker `test/kwcag-mapping.test.ts`), api 조회 계산(`GET /api/v1/audits/{id}`의 `kwcag`, 접근성 감점 행의 검사항목과 직접 쓴 제목), web 화면(장부의 KWCAG 열, 검사항목 탭 `?category=kwcag`, 점수 칸 한 줄, `features/kwcag`)으로 되어 있다. `POST /api/v1/audits`로 URL 하나의 성능·접근성 측정을 요청하고 `GET /api/v1/audits/{id}`로 카테고리별 점수·감점 내역·성능 지표를, `GET /api/v1/audits/{id}/lighthouse-audits/{lighthouseAuditId}`로 audit 하나의 위반 요소를 조회한다(4단계에서 확장). worker는 성능 점수가 가운데인 실행을 3회 중에서 고르고, 실패하면 재시도 후 FAILED를 보내며, 내부망 주소는 api·worker 양쪽에서 막는다. api에는 `audit`·`user` 도메인과 `common`(AMQP 설정, 에러 처리, URL 검사, 보안)이 있고 `target`은 아직 없다. 로그인은 GitHub·Google OAuth와 PostgreSQL 세션이고(`docs/architecture.md` 4.11), `/api/v1/me`로 내 정보 조회·탈퇴를, `/api/v1/me/audits`로 내 최근 측정 20건 조회와 기록에서 지우기를 한다. 측정 요청은 로그인해야 하고 측정에 사용자를 기록하며, 리포트 조회는 로그인 없이 된다. web에는 로그인 화면(`/login`), 계정 화면(`/account`, 로그아웃·삭제), 상단 바 계정 링크가 있다. 스케줄링은 7단계다. web은 측정 요청 화면(`/`, 주소 입력, 로그인했으면 최근 측정 표, 예시 장부), 결과 리포트 화면(`/audits/$auditId`, 감점 장부, 성능 지표 행의 원인 audit 목록), 상단 바의 측정 요청 입력까지 됐다. 시각 규칙은 `apps/web/DESIGN.md`. `apps/api/CLAUDE.md`와 `apps/web/CLAUDE.md`의 패키지·폴더 구조는 앞으로 만들 목표 구조이니, 파일이 이미 있다고 가정하지 말고 확인한다.

## 측정 흐름

1. api가 `audit.request` 큐에 측정 작업을 발행한다
2. worker가 작업을 꺼내 Lighthouse를 실행하고 `audit.result` 큐로 결과를 발행한다
3. api가 결과를 받아 PostgreSQL에 저장한다
4. performance를 요청하면 worker가 3회 재서 성능 점수가 가운데인 실행을 보낸다. 측정이 실패하면 3회 실패까지 다시 실행한 뒤 FAILED 결과를 발행한다. 처리하지 못한 메시지는 `audit.dlq`로 가고 api가 FAILED로 표시한다

## 명령어

- 인프라 실행: `docker compose -f infra/docker-compose.yml up -d` (또는 `pnpm infra:up`). RabbitMQ 관리 UI는 http://localhost:15672
- Node 패키지(루트에서, pnpm workspace): `pnpm install`, `pnpm test`, `pnpm lint`, `pnpm typecheck`, `pnpm build`
  - 패키지 하나만: `pnpm --filter @lighttrace/schema test`, `pnpm --filter @lighttrace/worker dev`
  - 테스트 하나만 (Vitest): `pnpm --filter @lighttrace/schema exec vitest run -t "accepts basic"`
  - 포맷: `pnpm format:check`, `pnpm format`
- api (apps/api에서): `./gradlew build`, `./gradlew test`, `./gradlew bootRun`. 헬스체크는 `GET /actuator/health`
  - 테스트 하나만: `./gradlew test --tests HealthEndpointTests` (메서드까지: `--tests 'HealthEndpointTests.healthReturnsUp'`)
  - 통합 테스트: `./gradlew integrationTest` (Docker 필요). `@Tag("integration")`이 붙은 테스트만 실행하며, `test`는 이 태그를 제외한다
  - E2E: `./gradlew e2eTest` (Docker 필요). worker 이미지를 빌드한 뒤(`buildWorkerImage`) `@Tag("e2e")` 테스트로 실제 worker 컨테이너까지 띄워 측정 흐름 전체를 확인한다. 첫 실행은 Chromium 이미지 빌드로 몇 분 걸린다
  - `./gradlew build`(`check`)는 `test`·`integrationTest`·`e2eTest`를 모두 실행한다
  - OpenAPI 문서: `./gradlew test`의 `OpenApiSnapshotTests`가 `apps/api/openapi.json`을 갱신한다(Docker 불필요). `CI=true`면 갱신하지 않고, 다르면 실패한다. 응답 DTO를 바꾸면 `openapi.json`과 web의 `schema.d.ts`를 함께 커밋한다
  - Windows PowerShell에서는 `.\gradlew.bat`
- worker 이미지 (루트에서): `docker build -f apps/worker/Dockerfile -t lighttrace-worker .` (빌드 컨텍스트는 레포 루트)
- 로컬에서 흐름 직접 확인: `pnpm infra:up` → apps/api에서 `./gradlew bootRun` → `pnpm --filter @lighttrace/worker dev`(로컬 Chrome 사용, Node 22.19 이상) 또는 `docker run --network lighttrace_default -e AMQP_URL=amqp://lighttrace:lighttrace@rabbitmq:5672 lighttrace-worker` → 측정 요청 후 응답의 `Location`을 GET. API 문서는 http://localhost:8080/swagger-ui.html (Try it out이 CSRF 헤더를 붙인다)
  - 측정 요청은 로그인이 필요하다. web 개발 서버(5173)에서 로그인해 측정한다. curl로 하려면 로그인한 브라우저의 `SESSION` 쿠키 값(개발자 도구)을 붙이고, POST·DELETE에는 CSRF 토큰도 넣는다(쿠키 값을 헤더로): `curl -c lt.cookies -b "SESSION=<브라우저의 값>" localhost:8080/api/v1/auth/csrf` → `curl -b lt.cookies -H "X-XSRF-TOKEN: $(awk '/XSRF-TOKEN/{print $7}' lt.cookies)" -X POST localhost:8080/api/v1/audits -H "Content-Type: application/json" -d '{"url":"https://example.com"}'` (api가 요청마다 SESSION 쿠키를 다시 써 줘서 `lt.cookies`에 함께 담긴다)
  - 로그인은 GitHub·Google OAuth App 키를 `apps/api/.env`(`.env.example`을 복사, 커밋 안 됨)에 두고 web 개발 서버(5173)에서 한다. 등록 방법은 `docs/local-dev.md`. 키가 없어도 api는 뜨고 로그인만 안 된다
  - localhost·사설망 주소는 SSRF 검사로 막힌다. 내 컴퓨터의 사이트를 재려면 api에 `--lighttrace.url-policy.allowed-hosts=<호스트>`, worker에 `URL_ALLOWED_HOSTS=<호스트>`를 준다
- web (루트에서 `pnpm --filter @lighttrace/web <명령>`, 또는 apps/web에서 `pnpm <명령>`)
  - 개발 서버: `dev` (http://localhost:5173. `/api`와 OAuth 경로 `/oauth2`·`/login/oauth2`는 8080의 api로 넘긴다)
  - `test`(Vitest, 루트 `pnpm test`에 포함), `typecheck`, `lint`(루트 `pnpm lint`), `build`
  - E2E: `e2e` (Playwright + axe. 프로덕션 빌드를 띄우고 api 응답은 고정 데이터로 바꿔 api 없이 돈다. 처음 한 번 `pnpm --filter @lighttrace/web exec playwright install chromium`). 루트 `pnpm test`에는 포함되지 않는다
  - API 타입: `apps/api/openapi.json`(커밋된 OpenAPI 문서)에서 `src/shared/api/schema.d.ts`를 생성한다. `dev`·`test`·`typecheck`·`build`·`e2e`가 먼저 생성하므로 따로 돌릴 일은 거의 없다(`gen:api`). api 서버는 필요 없다
  - 생성 타입이 커밋본과 같은지 검사: `check:api-types` (CI용)
- CI: `.github/workflows/ci.yml`이 `develop`·`main` 대상 PR과 두 브랜치 푸시에서 위 검사(web E2E, api 통합·E2E 포함)와 gitleaks를 돌린다. job 구성은 `docs/architecture.md` 4.13
- git pre-commit 훅: lefthook(`lefthook.yml`, 스크립트는 `scripts/git-hooks/`)이고 `pnpm install` 때 설치된다. 금지 파일(`.env*`, `*.pem`, `*.key`, `application-local.*`)과 5MB 초과 파일을 막고, gitleaks로 비밀값을 검사하며(설치 안 됐으면 안내만 출력), 스테이징된 ts/tsx에 Prettier 검사와 ESLint를 돌린다. 커밋 없이 실행: `pnpm exec lefthook run pre-commit`

TypeScript는 ESM + `module: NodeNext` + `verbatimModuleSyntax`라서, 상대 경로 import에 `.js` 확장자를 붙이고 타입만 가져올 때는 `import type`을 쓴다. 단 `apps/web`은 Vite가 번들하므로 `moduleResolution: Bundler`이고 상대 경로 import에 확장자를 붙이지 않는다.

## 항상 지킬 것

- 큐 메시지 형식을 바꿀 때는 `packages/schema`를 먼저 수정하고 메시지의 `version`을 올린다. 기존 `*.v1.schema.json`은 고치지 않고 `*.v2.schema.json`을 새로 만들며(`package.json` `exports`에도 추가), `examples/<메시지>/valid`·`invalid` 예시를 함께 추가한다
- 측정 결과 저장은 `jobId` 기준으로 멱등 처리한다 (같은 메시지가 두 번 올 수 있음)
- 설계를 바꾸는 결정을 하면 `docs/architecture.md`도 함께 수정한다
- 코드를 바꾸는 작업을 끝내면 완료를 보고하기 전에 `peer-review` 스킬로 제3자 리뷰를 받는다 (`.claude/skills/peer-review/SKILL.md`). 문서만 바꾼 작업과 리뷰 지적을 반영한 수정은 건너뛰고, 지적 중 무엇을 고칠지는 사용자가 정한다
