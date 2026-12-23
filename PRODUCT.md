# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

국내 웹 개발자. 프론트엔드에 한정하지 않고, 자기가 만들거나 운영하는 웹사이트의 성능과 접근성을 챙겨야 하는 개발자 전반이다.

- 하는 일: 측정할 URL을 등록하고, 점수가 언제 어떻게 바뀌었는지 확인하고, 접근성 위반이 KWCAG의 어느 조항에 해당하는지 보고 고칠 곳을 찾는다
- 그 밖의 사용자층(접근성 전담자, 기획자 등)은 확인되지 않았다

## Product Purpose

웹사이트의 성능·접근성을 Lighthouse로 정기 측정하고, 점수 추이를 추적하며, 접근성 결과를 한국형 웹 콘텐츠 접근성 지침(KWCAG) 기준으로 풀어서 보여준다.

풀려는 문제:

- Lighthouse 결과는 실행 시점의 스냅샷이라 점수가 언제 어떻게 바뀌었는지 알기 어렵다
- 기존 모니터링 도구(DebugBear, SpeedCurve 등)는 영어권 개발자 대상이고 유료다
- KWCAG 기준으로 접근성 결과를 정리해 주는 도구가 거의 없다

성공 기준은 두 가지다. 외부 사용자가 실제로 쓰는 서비스로 공개해 운영하는 것, 그리고 그 설계·운영 과정을 포트폴리오로 보여 줄 수 있는 것.

## Positioning

- **KWCAG 매핑**: Lighthouse 접근성 항목을 KWCAG 조항에 연결해 "어느 조항을 위반했는지" 보여준다. 영어권 모니터링 도구에는 없는 기준이다
- **정기 측정과 추이**: 한 번 재고 끝나지 않고 주기적으로 측정해 점수 변화를 추적한다
- **일관된 측정**: PageSpeed Insights API를 쓰지 않고 Lighthouse를 직접 실행해 측정 설정을 통제한다. 성능은 3회 측정해 점수가 가운데인 실행을 저장하므로 추이 비교가 덜 흔들린다

## Operating Context

- 사용 흐름: URL로 측정 요청 → 측정 진행(수십 초~몇 분, 화면은 폴링으로 상태 갱신) → 결과 리포트(카테고리별 점수, 실패한 audit, 성능 지표 값, 위반 노드) → 정기 측정 대상 등록 → 점수 추이 확인
- 측정 실패도 원인 코드(`ERRORED_DOCUMENT_REQUEST`, `PAGE_HUNG`, `BLOCKED_URL`, `TIMEOUT` 등)와 함께 리포트까지 전달된다
- 리포트 공유가 핵심 사용 방식이다. 필터·기간 같은 화면 상태를 링크로 그대로 공유할 수 있어야 한다
- 화면 대부분은 로그인 후 쓰는 대시보드다. 공개 리더보드처럼 검색 노출이 필요한 페이지는 나중에 따로 검토한다

## Capabilities and Constraints

현재 있는 것 (`docs/architecture.md` 8절 5단계까지):

- `POST /api/v1/audits`로 URL 하나의 performance·accessibility 측정 요청, `GET /api/v1/audits/{id}`로 카테고리별 점수·감점 내역·성능 지표 조회, audit별 위반 요소(selector·snippet·explanation) 조회
- audit 제목·설명은 Lighthouse 한국어 로케일 문구다
- 측정 상태: `PENDING` → `COMPLETED` 또는 `FAILED`
- 내부망·localhost 주소는 측정할 수 없다 (SSRF 차단, 막히면 400)
- 저장되는 LHR은 요청한 카테고리의 audit만 남긴 것이다. 스크린샷·filmstrip·trace는 저장하지 않는다
- KWCAG 2.2 결과: 리포트의 감점 장부에 검사항목 번호, 검사항목 33개 탭(상태, 자동 검사 범위, 이은 audit과 위반 요소), 점수 칸의 위반 수와 자동 검사의 한계
- 계정: GitHub·Google 로그인, 최근 측정 기록(20건), 탈퇴. 측정 요청은 로그인해야 하고 리포트는 링크로 누구나 본다. 이름과 공급자 쪽 고유 ID만 저장한다. 탈퇴하면 측정은 주인 없이 남는다

아직 없는 것:

- 정기 측정과 점수 추이 (7단계), 배포 (8단계)
- 측정 대상 도메인

범위에서 제외 (당분간): 로그인이 필요한 페이지 측정, 실사용자 데이터(RUM) 수집, 사이트 전체 자동 크롤링

정하지 않은 것: 배포 환경, 요금 정책

KWCAG 기준: KWCAG 2.2(KS X OT0003:2022)의 검사항목 33개. 매핑 데이터는 `packages/kwcag`의 JSON이고 리포트를 조회할 때 적용한다(`docs/architecture.md` 4.12). 자동 검사가 닿는 검사항목은 16개이고 그것도 일부만 확인하므로, 화면에서 "준수·통과·인증"이라는 말을 쓰지 않는다

용어: 측정(audit), 측정 대상(target), 카테고리(performance, accessibility), 점수는 0~1 값을 화면에서 0~100으로 보여 준다

## Brand Commitments

- 이름: LightTrace
- 화면 언어는 한국어만 지원한다

## Evidence on Hand

- 실제 측정 결과: E2E 테스트용 접근성 위반 페이지, 로컬에서 잰 example.com·ko.wikipedia·github.com·naver.com의 LHR 크기 기록(`docs/architecture.md` 4.7)
- 사용자, 사용 후기, 고객 사례, 사용량 수치는 없다. 화면이나 소개 문구에 만들어 넣지 않는다

## Product Principles

1. 숫자만 보여 주지 않고, 무엇을 고쳐야 하는지까지 보여 준다. 접근성은 KWCAG 조항으로, 성능은 지표 값과 원인 audit으로 연결한다
2. 비교할 수 있는 측정만 쌓는다. 설정이 다른 측정을 같은 추이선에 섞지 않는다
3. 실패도 결과다. 측정이 실패하면 숨기지 않고 원인을 사용자가 알아들을 말로 보여 준다
4. 접근성 도구이므로 앱이 먼저 접근성 기준을 지킨다

## Accessibility & Inclusion

앱 자체가 접근성 기준을 지킨다 (세부 규칙은 `apps/web/CLAUDE.md`).

- 의미에 맞는 HTML 요소, 모든 인터랙션 키보드 조작, 포커스 표시 유지
- 색만으로 정보를 전달하지 않는다. 점수 등급 색에는 숫자나 텍스트를 함께 둔다
- 차트에는 같은 데이터를 담은 표나 텍스트 요약을 함께 둔다
- Playwright E2E에 axe 검사를 넣는다
- 앱 자체의 목표 기준은 WCAG 2.2 AA(E2E axe 검사)다. 측정 결과를 KWCAG 2.2로 풀어 주지만, 앱 자체의 KWCAG 준수 수준은 따로 정하지 않았다
