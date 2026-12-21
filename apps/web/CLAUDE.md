# apps/web — React 프론트엔드

측정 요청, 측정 결과 리포트, 점수 추이, KWCAG 위반 목록을 보여주는 웹 앱.
데이터는 모두 `apps/api`의 REST API(`/api/v1/...`)에서 가져온다.

## 스택

- TypeScript (strict), React, Vite
- 라우팅: TanStack Router (파일 기반 라우팅, Vite 플러그인)
- 서버 상태: TanStack Query
- 클라이언트 상태: Zustand
- 스타일: Tailwind CSS
- 폼: React Hook Form + Zod
- 차트: Recharts (점수 추이)
- API 타입: springdoc이 만든 OpenAPI 문서에서 openapi-typescript로 생성, 호출은 openapi-fetch
- 테스트: Vitest + Testing Library, E2E는 Playwright
- 패키지 매니저: pnpm, 린트·포맷: ESLint + Prettier

## 명령어 (apps/web에서 실행)

- 개발 서버: `pnpm dev` (http://localhost:5173. `/api`·`/oauth2`·`/login/oauth2`는 Host를 바꾸지 않고 http://localhost:8080 으로 프록시, `dev-proxy.ts`)
- 빌드: `pnpm build` (타입 검사 후 `vite build`)
- 테스트: `pnpm test` (`vitest run`, watch 없이 1회 실행). 하나만: `pnpm exec vitest run -t "polls while"`
- E2E: `pnpm e2e` (Playwright. 처음 한 번 `pnpm exec playwright install chromium`)
- 타입 검사: `pnpm typecheck` (`tsconfig.json` = src, `tsconfig.node.json` = 설정 파일·e2e)
- 린트: `pnpm lint` (루트 `eslint.config.js`. React Hooks, jsx-a11y strict, TanStack Query·Router 규칙)
- API 타입 재생성: `pnpm gen:api` (`../api/openapi.json` → `src/shared/api/schema.d.ts`, api 서버 불필요). `dev`·`test`·`typecheck`·`build`·`e2e`가 먼저 실행한다. 생성된 `schema.d.ts`는 커밋한다
- 생성 타입 검사: `pnpm check:api-types` (다시 생성해 커밋본과 다르면 실패, CI용)
- 포맷: 루트에서 `pnpm format`. apps/web에서 `prettier`를 직접 돌리면 루트 `.prettierignore`가 적용되지 않아 생성 파일(`schema.d.ts`, `routeTree.gen.ts`)까지 바뀐다

## 폴더 구조

기능(feature)별로 나누고, 여러 기능이 같이 쓰는 것만 `shared`에 둔다.

```
src/
├── app/            라우터 생성, 전역 Provider(QueryClient 등)
├── routes/         TanStack Router 파일 기반 라우트. 조립만 하고 로직은 features에 둔다
│   ├── __root.tsx    루트 레이아웃
│   └── audits/       예: audits/$auditId.tsx → /audits/:auditId
├── routeTree.gen.ts  라우터 플러그인이 생성하는 파일 (직접 수정 금지)
├── features/
│   ├── audit/        측정 요청, 결과 리포트
│   │   ├── api/        쿼리 키, useQuery/useMutation 훅
│   │   ├── components/
│   │   └── model/      Zustand 스토어, 타입, 변환 로직
│   ├── target/       측정 대상, 정기 측정 설정
│   └── kwcag/        KWCAG 매핑 결과 표시
└── shared/
    ├── api/          openapi-fetch 클라이언트, 생성된 타입(schema.d.ts)
    ├── ui/           버튼, 모달 등 공통 컴포넌트
    └── lib/          유틸 함수
```

- 한 feature가 다른 feature 내부 파일을 직접 import하지 않는다. 필요하면 그 feature의 `index.ts`에서 내보낸 것만 쓴다
- `shared`는 `features`를 import하지 않는다

## 화면 디자인

- 시각 규칙(색 토큰, 글꼴, 괘선, 장부 표, 동작)은 `DESIGN.md`(`.impeccable/design.json`)에 있다. 색은 `src/styles.css`의 `@theme` 토큰만 쓰고 값을 직접 쓰지 않는다
- 화면별 방향과 결정은 `.impeccable/surfaces/`의 브리프에 있다 (결과 리포트: `src-routes-audits-auditid-tsx.md`, 측정 요청: `src-routes-index-tsx.md`, 로그인·계정: `src-routes-login-tsx.md`)
- 점수 등급은 Lighthouse와 같다(0–49 나쁨, 50–89 보통, 90–100 좋음, `features/audit/model/grade.ts`). 등급 색 옆에는 항상 등급 글자를 둔다

## 상태 관리 규칙

- **서버에서 온 데이터는 TanStack Query로만 관리한다.** Zustand에 서버 데이터를 복사해 두지 않는다
- **Zustand는 URL에 둘 필요 없는 클라이언트 UI 상태에만 쓴다** (열린 패널, 비교 대상으로 고른 측정 등). 필터처럼 링크로 공유할 만한 상태는 search params에 둔다. 스토어는 feature별로 나누고 전역 스토어 하나에 몰지 않는다
- 쿼리 키는 feature마다 `api/queryKeys.ts`의 키 팩토리로 만든다 (예: `auditKeys.detail(id)`)
- 측정이 진행 중(`PENDING`)인 결과는 `refetchInterval`로 폴링하고, `COMPLETED`·`FAILED`가 되면 멈춘다 (`features/audit/api/queries.ts`의 `pollInterval`). api의 측정 상태는 이 세 가지뿐이다
- 변경 후에는 관련 쿼리를 `invalidateQueries`로 갱신한다

## 라우팅 규칙

- 라우트는 `src/routes/` 아래 파일로 만든다. `routeTree.gen.ts`는 플러그인이 생성하므로 직접 수정하지 않는다
- 이동은 `Link`와 `useNavigate`를 쓰고, 경로와 파라미터는 타입 검사를 통과하게 작성한다 (문자열로 URL을 조립하지 않는다)
- 필터, 기간, 정렬처럼 공유 가능한 화면 상태는 search params에 두고 `validateSearch`에서 Zod로 검증한다. 이런 값은 Zustand에 두지 않는다
- 페이지 진입 시 필요한 데이터는 라우트 `loader`에서 `queryClient.ensureQueryData`로 미리 불러오고, 컴포넌트에서는 같은 쿼리 옵션으로 `useSuspenseQuery`를 쓴다. 쿼리 옵션은 feature의 `api/`에 `queryOptions`로 정의해 loader와 컴포넌트가 함께 쓴다
- 라우트 단위 코드 분할은 플러그인의 자동 코드 분할을 사용한다

## API 연동 규칙

- API 요청·응답 타입을 손으로 작성하지 않는다. `shared/api/schema.d.ts`(생성 파일)의 타입을 쓴다. 생성 파일은 직접 수정하지 않는다. 원본은 api가 관리하는 `apps/api/openapi.json`이다(`./gradlew test`가 갱신)
- 생성된 응답 타입의 필드는 모두 있고, null이 될 수 있는 필드만 `T | null`이다 (api의 `OpenApiConfig`와 `@Nullable`). 선택 필드(`?`)로 바꿔 다루지 않는다
- 호출은 `shared/api/client.ts`의 `api`(openapi-fetch)로 하고, 결과는 `unwrap`으로 꺼낸다. 성공 여부는 HTTP 상태로 판단하고(본문 없는 204는 `undefined`), 실패하면 `ApiError`(status, ProblemDetail, `fieldErrors`)를 던진다
- 에러 응답은 `ProblemDetail` 형식이다. 공통 처리는 `shared/api`에서 하고, 화면에는 `detail` 메시지(`ApiError.message`)를 보여준다. 4xx는 다시 시도하지 않는다 (`app/queryClient.ts`)
- ProblemDetail의 확장 필드(예: 검증 실패의 `errors`)는 응답 최상위에 온다. 생성 타입의 `ProblemDetail.properties`는 실제 응답에 없으니 쓰지 않고 `ApiError.fieldErrors`를 쓴다
- 폼 입력 검증은 Zod 스키마로 하고, 서버 검증 에러도 폼 필드에 연결한다

## 접근성 규칙

이 서비스는 접근성 측정 도구이므로, 앱 자체가 접근성 기준을 지킨다.

- 의미에 맞는 HTML 요소를 먼저 쓴다 (클릭 가능한 건 `button`/`a`, `div`에 onClick 금지)
- 모든 인터랙션은 키보드로 가능해야 하고, 포커스 표시를 없애지 않는다
- 이미지에는 `alt`, 아이콘 버튼에는 `aria-label`을 단다
- 색만으로 정보를 전달하지 않는다. 점수 색상(좋음/보통/나쁨)에는 숫자나 텍스트를 함께 표시한다
- 차트에는 같은 데이터를 담은 표나 텍스트 요약을 함께 제공한다
- 컴포넌트 테스트에서 Testing Library는 `getByRole`, `getByLabelText`를 우선 사용한다
- Playwright E2E에 axe 검사를 포함한다 (`e2e/fixtures.ts`의 `expectNoA11yViolations`, WCAG 2.2 AA + best-practice)

## 테스트 규칙

- 라우트 단위 테스트는 `src/test/render.tsx`의 `renderRoute(path)`로 실제 라우터·loader를 거쳐 그리고, api 응답은 `src/test/api.ts`의 `mockApi`로 전역 fetch를 바꿔 고정한다(테스트가 끝나면 `setup.ts`가 되돌린다). 라우트 옆 테스트 파일(`*.test.tsx`)은 라우터 플러그인이 라우트로 보지 않는다
- E2E(`e2e/`)는 프로덕션 빌드(`vite build && vite preview`)를 띄우고, `mockApi(page, ...)`(`page.route`)로 api 응답을 고정한다. api·worker 없이 화면과 접근성만 확인한다. 실제 측정 흐름 전체는 api의 `e2eTest`가 맡는다
- 테스트 데이터는 생성된 타입으로 만든다 (`src/test/fixtures.ts`, `e2e/fixtures.ts`). api 응답 형식이 바뀌면 타입 검사에서 걸린다
- 리포트 테스트 데이터는 실제 측정 결과에서 가져온 `src/test/data/reports.ts`(KWCAG 결과는 `kwcag.ts`)를 단위 테스트와 E2E가 함께 쓴다. 두 파일은 서로와 `schema.d.ts` 타입만 import한다(E2E의 `tsconfig.node.json`에서도 컴파일되게)
