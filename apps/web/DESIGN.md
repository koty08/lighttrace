---
name: LightTrace
description: 점수를 통장 잔액처럼 읽는 웹 성능·접근성 측정 리포트
colors:
  bar: "#1f4d43"
  bar-deep: "#173d35"
  bar-line: "#4f8274"
  bar-ink: "#eef4ef"
  bar-muted: "#c3d8cc"
  paper: "#eef4ef"
  paper-open: "#e2ece5"
  paper-raised: "#f7faf7"
  ink: "#1d2a44"
  ink-muted: "#4b5a73"
  ink-soft: "#5d6a80"
  rule: "#b9cdbf"
  rule-soft: "#cbdacf"
  debit: "#b3261e"
  debit-wash: "#f6e3df"
  clause: "#2f5fa7"
  grade-good: "#1d6b3c"
  grade-average: "#8a4b00"
  grade-poor: "#b3261e"
  selection: "#c3dcf0"
  github: "#24292f"
  github-ink: "#ffffff"
  google: "#ffffff"
  google-line: "#747775"
  google-ink: "#1f1f1f"
typography:
  display:
    fontFamily: "Pretendard Variable, Pretendard, system-ui, sans-serif"
    fontSize: "56px"
    fontWeight: 800
    lineHeight: 1.1
    letterSpacing: "-0.03em"
    fontFeature: "tnum"
  headline:
    fontFamily: "Pretendard Variable, Pretendard, system-ui, sans-serif"
    fontSize: "24px"
    fontWeight: 700
    letterSpacing: "-0.01em"
  balance-total:
    fontFamily: "Pretendard Variable, Pretendard, system-ui, sans-serif"
    fontSize: "28px"
    fontWeight: 800
    lineHeight: 1
    letterSpacing: "-0.02em"
    fontFeature: "tnum"
  title:
    fontFamily: "Pretendard Variable, Pretendard, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 700
  body:
    fontFamily: "Pretendard Variable, Pretendard, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.43
    fontFeature: "tnum"
  label:
    fontFamily: "Pretendard Variable, Pretendard, system-ui, sans-serif"
    fontSize: "13px"
    fontWeight: 400
  column-head:
    fontFamily: "Pretendard Variable, Pretendard, system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 500
  mono:
    fontFamily: "ui-monospace, SFMono-Regular, Consolas, Liberation Mono, monospace"
    fontSize: "12.5px"
    fontWeight: 400
    lineHeight: 1.625
rounded:
  chip: "2px"
  snippet: "3px"
  control: "4px"
  mark: "6px"
spacing:
  gutter: "16px"
  gutter-sm: "32px"
  cell-x: "8px"
  cell-x-sm: "12px"
  cell-y: "11px"
  section: "48px"
components:
  bar-input:
    backgroundColor: "{colors.bar-deep}"
    textColor: "{colors.bar-ink}"
    rounded: "{rounded.control}"
    padding: "0 12px"
    height: "34px"
    width: "320px"
  bar-submit:
    backgroundColor: "{colors.bar-ink}"
    textColor: "{colors.bar}"
    rounded: "{rounded.control}"
    padding: "0 16px"
    height: "34px"
  button-outline:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    padding: "0 14px"
    height: "34px"
  button-outline-hover:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.paper}"
  page-input:
    backgroundColor: "{colors.paper-raised}"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    padding: "0 14px"
    height: "48px"
  page-submit:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.paper}"
    rounded: "{rounded.control}"
    padding: "0 20px"
    height: "48px"
  example-tag:
    textColor: "{colors.ink-muted}"
    rounded: "{rounded.chip}"
    padding: "1px 6px"
  button-ink:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.paper}"
    rounded: "{rounded.control}"
    padding: "0 14px"
    height: "32px"
  tab-current:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    padding: "8px 16px"
  tab:
    backgroundColor: "transparent"
    textColor: "{colors.ink-muted}"
    padding: "8px 16px"
  ledger-row-open:
    backgroundColor: "{colors.paper-open}"
    textColor: "{colors.ink}"
  ledger-row-failed:
    backgroundColor: "{colors.debit-wash}"
    textColor: "{colors.ink}"
  code-chip:
    textColor: "{colors.ink}"
    rounded: "{rounded.chip}"
    padding: "0 4px"
  snippet:
    backgroundColor: "{colors.paper-raised}"
    textColor: "{colors.ink}"
    rounded: "{rounded.snippet}"
    padding: "8px 12px"
---

# Design System: LightTrace

## Overview

**Creative North Star: "통장 정리"**

LightTrace의 리포트는 은행 통장을 정리기에 넣었을 때 찍혀 나오는 한 장처럼 읽힌다. 100.0에서 시작해 audit마다 감점이 한 줄씩 찍히고, 잔액 열이 현재 점수에 닿는다. 짙은 청록 상단 바 아래 옅은 민트 지면이 깔리고, 그 위의 정보는 표준 웹 컴포넌트(탭, 표, 버튼, 입력)로만 그린다. 통장 무늬, 종이 질감, 장식 그림은 없다. 세계관은 색과 괘선과 숫자 정렬에서만 드러난다.

밀도는 업무 도구 수준이다. 점수는 왼쪽 점수 칸 한 곳에서만 크게 보이고, 화면 대부분은 "어디서 몇 점이 빠졌고 무엇부터 고치나"를 찾는 장부 표에 쓴다. 숫자는 모두 tabular-nums로 열을 맞추고, 한국어는 어절 단위로 줄을 바꾼다(`word-break: keep-all`). 밝은 화면만 있다. 색은 모두 `@theme` 토큰이라 다크 모드는 나중에 토큰을 더해 붙인다.

거부하는 것: 원형 게이지와 신호등 색 점으로 된 Lighthouse 복제 배치.

**Key Characteristics:**
- 점수는 잔액이다. 장부의 모든 행에서 잔액 = 앞 행 잔액 − 감점이 정확히 맞는다
- 의미를 가진 잉크는 남색(본문)·적색(감점)·청색(조항·링크) 세 가지
- 괘선은 1px 한 종류(진하기 두 단계), 합계 행 위아래만 2px
- 그림자 없는 평면. 깊이는 지면 색 세 단계로 낸다
- 움직임은 측정 중이던 화면에서 측정이 끝나 장부가 찍히는 순간 한 번, 배경에만

## Colors

짙은 청록과 옅은 민트의 두 지면 위에, 뜻을 가진 잉크 세 가지와 등급 색 세 가지만 올린다.

### Primary
- **통장 청록** (`bar`): 상단 바 바탕. 화면 맨 위 56px 띠에만 쓰고, 지면에는 쓰지 않는다
- **깊은 청록** (`bar-deep`): 상단 바 안의 입력칸 바탕과 로고 마크의 바탕
- **청록 괘선** (`bar-line`): 상단 바 입력칸 테두리
- **바 글자** (`bar-ink`), **바 보조 글자** (`bar-muted`): 상단 바 위의 글자와 placeholder. 측정하기 버튼은 `bar-ink` 바탕에 `bar` 글자로 뒤집는다

### Secondary
- **감점 적색** (`debit`): 감점 숫자(−4.5), 감점 합계, "측정 실패" 글자, 입력 오류 메시지. 감점 말고는 쓰지 않는다
- **감점 바탕** (`debit-wash`): 장부의 실패 행 바탕 한 곳

### Tertiary
- **조항 청색** (`clause`): KWCAG 검사항목 번호(장부의 KWCAG 열, 검사항목 표의 번호 열, 점수 칸의 KWCAG 줄)와 본문 속 링크. 장부의 번호는 그 검사항목을 펼친 검사항목 탭으로 가는 링크다

### Neutral
- **민트 지면** (`paper`): 페이지 바탕. 현재 탭 바탕도 지면과 같아 탭이 지면에 이어진다
- **펼친 지면** (`paper-open`): 펼친 장부 행. 제목 행과 상세 행을 함께 칠한다
- **밝은 지면** (`paper-raised`): 위반 요소 snippet 상자, 떠 있는 오류 메시지, 측정 요청 화면의 큰 주소 입력칸
- **남색 잉크** (`ink`): 본문, 잔액, 진한 괘선(열 머리 아래, 합계 행, 탭 테두리), 포커스 링
- **흐린 잉크** (`ink-muted`): 측정 정보, 열 머리, 비활성 탭, 시작 행
- **옅은 잉크** (`ink-soft`): 순번, 행 아래 보조 줄, 감점·통과 건수. 지면 위 12px에서 4.5:1을 지키는 가장 옅은 글자다
- **괘선** (`rule`): 헤더 아래, 점수 칸과 장부 사이 세로선, 점수 칸 구분선
- **옅은 괘선** (`rule-soft`): 장부 행 사이, 상세 표 행 사이
- **선택 하늘색** (`selection`): 텍스트 선택 바탕. `::selection`에서만 쓴다

### 등급 색
- `grade-good` 좋음(90–100), `grade-average` 보통(50–89), `grade-poor` 나쁨(0–49). 구간은 Lighthouse와 같고 `src/features/audit/model/grade.ts`가 정한다. 등급 글자에만 쓰고, 화면 코드는 같은 파일의 `GRADE_COLOR`(등급 → 글자 색 토큰)로 가져다 쓴다

### 공급자 색
- `github`·`github-ink`, `google`·`google-line`·`google-ink`: 로그인 화면의 공급자 버튼에만 쓴다. 각 공급자의 공식 버튼 모양(GitHub 검정 바탕에 흰 글자, Google 흰 바탕에 회색 테두리와 네 색 G)을 따른다. 로고의 색은 로고 안에만 있다

### Named Rules
**The 잉크 세 가지 Rule.** 남색은 읽을 것, 적색은 빠진 점수, 청색은 조항과 링크. 이 세 의미 말고 새 강조색을 만들지 않는다. 공급자 버튼의 색은 그 공급자의 것이라 이 규칙 밖이고, 다른 곳에 쓰지 않는다. 되돌릴 수 없는 계정 삭제 버튼도 적색이 아니라 잉크다(적색은 빠진 점수와 오류).

**The 등급 글자 Rule.** 등급 색은 언제나 등급 글자(좋음·보통·나쁨)와 함께 나온다. 색 점, 색 막대, 색만 칠한 숫자로 등급을 나타내지 않는다.

**The 토큰만 Rule.** 화면 코드의 색은 `@theme` 토큰만 쓴다. 투명도 변형(`ink/[0.07]` 등)은 토큰에서 만든다.

## Typography

**Body Font:** Pretendard Variable (with Pretendard, system-ui). 직접 호스팅한 동적 서브셋
**Label/Mono Font:** ui-monospace (with SFMono-Regular, Consolas, Liberation Mono)

**Character:** 글꼴 하나를 굵기로만 나눈다. 크기 대비는 점수 숫자에 몰아 두고 나머지는 14px 안팎에서 굵기와 잉크 농도로 위계를 낸다. 코드·selector·snippet은 고정폭이고, 고정폭에서는 tabular-nums를 끈다.

### Hierarchy
- **Display** (800, 56px, 1.1, −0.03em): 점수 칸의 카테고리 점수. 좁아지면 44px(sm), 40px. 뒤의 `/100`은 20px 500 흐린 잉크. 화면에서 가장 큰 글자는 이것뿐이다
- **Headline** (700, 24px, −0.01em): 헤더의 측정 주소. 모바일 20px. 72자를 넘으면 가운데를 줄이고 "전체 주소 보기"를 둔다
- **합계 잔액** (800, 28px, 1, −0.02em): 장부 마지막 "현재 점수" 행의 잔액. 모바일 20px
- **Title** (700, 16px): 장부 아래 "감점 없는 개선 제안" 같은 구역 제목
- **Body** (400–500, 14px): 장부 셀, 탭, 버튼. 감점·잔액 숫자는 700. 상세 설명문은 leading-relaxed, 최대 68ch
- **Label** (400, 13px): 측정 정보 줄, 점수 칸 이름, 상세 소제목(600)과 상세 표
- **Column head** (500, 12px, 흐린 잉크): 장부 열 머리. 행 아래 보조 줄도 12px 옅은 잉크
- **Mono** (12.5px, leading-relaxed): snippet 상자. 본문 속 코드 조각은 글자의 0.88em

### Named Rules
**The 한 곳만 크게 Rule.** 큰 숫자는 점수 칸의 점수와 장부 합계 행 잔액 두 곳뿐이다. 다른 지표를 카드 숫자로 키우지 않는다.

**The 열 맞춤 Rule.** 숫자 열은 오른쪽 정렬, 줄바꿈 없음, tabular-nums. 감점은 `−4.5`처럼 진짜 빼기 기호(U+2212)와 소수 첫째 자리로 적는다.

**The 조각은 한 덩어리 Rule.** 24자 이하의 코드 조각은 뒤에 붙은 조사와 함께 줄바꿈 없이 둔다(`[role]을(를)`). 행 아래 보조 줄의 식별자도 끊지 않는다. 긴 코드만 줄바꿈을 허용한다.

## Layout

본문은 넓은 화면(lg, 1024px)에서 두 칸이다. 왼쪽 300px 점수 칸, 오른쪽 나머지가 장부(`grid-cols-[300px_minmax(0,1fr)]`). 두 칸 사이 세로 괘선은 상단 바를 뺀 화면 높이(`100dvh − 3.5rem`)까지 이어진다. lg 아래에서는 점수 칸이 장부 위의 가로 띠가 되고 카테고리가 두 개면 두 열로 나란히 선다.

가장자리 여백은 16px, sm(640px)부터 32px. 상단 바는 56px이고, 좁은 화면에서는 입력칸이 로고 아래 한 줄로 내려간다. 장부 셀은 위아래 11px, 좌우 8px(sm부터 12px). 장부 아래 구역 사이는 48px.

장부 표는 `table-layout: fixed`이고 너비는 열 머리 칸에 준다. 행을 펼쳐도 열이 움직이지 않는다. 열은 좁아질 때 한 칸씩 접힌다: md(768px) 아래에서 KWCAG 열, sm 아래에서 순번·위반 요소(또는 측정값) 열. 접는 열은 `display: none`으로 빼지 않고 너비와 좌우 여백만 0으로 만든다(`foldSm`, `foldMd`). 열 수가 화면 너비와 관계없이 같아 펼친 상세 행의 `colSpan`이 늘 맞고, 칸의 내용은 `sr-only`로 화면 읽기 프로그램에 남는다. 접힌 열의 값은 적요 아래 보조 줄로 옮겨 보여 주고, 이 줄은 `aria-hidden`이다. 예외는 링크인 KWCAG 번호다: 접힌 칸에서는 `display: none`으로 빼서(보이지 않는 링크에 포커스가 가지 않게) 보조 줄에서만 보이고 읽히며, 보조 줄의 링크는 높이를 24px로 키운다(WCAG 2.5.8). 링크가 아닌 사유 글자("대응 항목 없음")는 예외가 아니라 다른 값처럼 칸에서 읽힌다. 칸 하나만 내용을 빼므로 열 수는 그대로다.

### Named Rules
**The 격자는 그대로 Rule.** 측정 중·실패·완료 세 상태에서 장부의 탭과 열은 같다. 측정이 끝나면 칸이 채워질 뿐 격자는 움직이지 않는다.

## Elevation & Depth

그림자 없는 평면이다. 깊이는 지면 색 세 단계로 낸다: 기본 `paper`, 펼친 행 `paper-open`(한 단계 어둡게), snippet 상자와 측정 요청 화면의 큰 입력칸 `paper-raised`(한 단계 밝게). 예외는 다른 내용을 덮는 두 가지로, `ink` 14% 농도(`color-mix`)의 옅은 그림자 `0 6px 16px`를 쓴다: 상단 바 입력칸 아래에 뜨는 오류 메시지, 계정 삭제 확인 대화상자(`paper-raised`, 1px `rule` 테두리, 뒤는 `ink` 40% 막).

### Named Rules
**The 지면 세 단계 Rule.** 카드나 그림자로 층을 만들지 않는다. 덮는 것이 아니면 그림자가 없다.

## Shapes

모서리는 거의 직각이다. 버튼·입력칸·오류 메시지·건너뛰기 링크 4px, snippet 상자 3px, 코드 조각과 단축키 표시 2px, 로고 마크 6px. 테두리는 1px 실선이고 `rule-soft`(행 사이), `rule`(구역 사이), `ink`(열 머리 아래, 탭, 테두리 버튼) 세 농도다. 합계 행의 위아래 선만 2px `ink`다. 열린 탭은 테두리 상자의 아래 변을 지면 색으로 덮어 아래 괘선과 이어지는 서류철 탭 모양이다.

로고 마크는 둥근 사각형(6px) 안에 계단처럼 내려가는 선 하나다. 점수가 단계적으로 깎이는 장부를 그린 것이고, 파비콘도 같다(`public/favicon.svg`, `bar` 바탕에 `bar-ink` 선).

## Components

### Buttons
도장처럼 단정하다. 높이가 정해진 작은 사각형이고 크기 변화나 그림자가 없다.
- **Shape:** 4px 모서리
- **측정하기 (상단 바):** `bar-ink` 바탕, `bar` 글자, 700, 34px. 누르는 중에는 "요청하는 중…"으로 바뀌고 흐려진다
- **측정하기 (측정 요청 화면):** 큰 입력칸 오른쪽의 잉크 버튼. `ink` 바탕, `paper` 글자, 700 16px, 48px, 좌우 20px. hover에서 `ink` 85% 농도, 누르는 중에는 "요청하는 중…"과 60% 불투명도
- **링크 복사 (테두리):** 1px `ink` 테두리, `ink` 글자, 34px. hover에서 `ink` 바탕과 `paper` 글자로 뒤집힌다. 결과는 버튼 왼쪽 상태 글자로 2.5초 알린다
- **다시 측정 (잉크):** `ink` 바탕, `paper` 글자, 600 13px, 32px. 실패 행 안에서만 쓴다
- **글자 버튼:** "더 보기", "전체 주소 보기"는 밑줄 글자이고 hover에서 밑줄이 빠진다
- **로그인하고 다시 측정:** 로그인 전의 실패 행에서 "다시 측정" 자리에 같은 잉크 버튼 모양의 링크
- **공급자 버튼 (로그인 화면):** 단 너비 가득, 40px, 4px, 600 14px, 가운데에 18px 로고와 "GitHub으로 계속하기"·"Google로 계속하기". 페이지 이동이라 `<a>`다. 색은 공급자 색. 세로로 10px 간격
- **로그아웃·계정 삭제 (계정 화면):** 링크 복사와 같은 테두리 버튼. 삭제 확인 대화상자 안에서만 "계정 삭제"가 `ink` 바탕 버튼이고 "취소"는 테두리 버튼이다. 대화상자는 처음 포커스를 취소에 둔다

### Inputs / Fields
- **Style:** 상단 바 위의 입력칸. `bar-deep` 바탕, 1px `bar-line` 테두리, `bar-ink` 글자, 4px, 34px, 넓은 화면 320px
- **큰 입력칸 (측정 요청 화면):** `paper-raised` 바탕, 1px `ink` 테두리, `ink` 글자 16px, placeholder `ink-soft`, 4px, 48px, 좌우 14px. 이름표는 화면 제목("측정할 주소")의 label이 맡는다
- **Focus:** 전역 포커스 링(2px 실선, 2px 띄움). 상단 바 위에서는 링 색이 `bar-ink`
- **Error:** 상단 바 입력칸은 아래 오른쪽에 떠 있는 `paper-raised` 상자, 1px `debit` 테두리, `debit` 글자 13px. 큰 입력칸은 떠 있는 상자 없이 입력칸 바로 아래 `debit` 글자 13px(`role="alert"`)를 두고, 입력칸 테두리를 `debit`으로 바꾼다(`aria-invalid`)

### Navigation
- **상단 바:** 로고(18px 800), 있는 기능만 보이는 내비, 오른쪽 측정 요청. 현재 위치는 2px `bar-ink` 밑줄. 아직 없는 기능은 내비에 띄우지 않는다. 오른쪽 측정 요청은 측정 요청 화면(`/`)에서 숨긴다. 그 화면에 큰 입력칸이 있어 입력칸을 하나로 둔다. 로그인 화면(`/login`)에서도 숨긴다(누르면 로그인 화면으로 돌아올 뿐이다). 나머지 화면에는 늘 있다
- **계정 링크:** 상단 바 오른쪽 끝(좁은 화면에서는 로고 줄 오른쪽). 로그인 전 "로그인", 로그인 후 내 이름(→ 계정 화면, 화면 읽기 이름은 "이름 계정"). `bar-ink` 14px, hover에서 밑줄. 이름은 좁은 화면 7rem, 넓은 화면 12rem에서 말줄임한다. 로그인 화면에서는 로그인 링크를 띄우지 않는다
- **카테고리 탭:** 장부 위 링크 탭. "접근성 감점 내역 5건"처럼 건수를 글자로 적는다. 접근성 탭 바로 뒤에 "KWCAG 검사항목 위반 3개" 탭이 온다(측정 중·실패에는 "KWCAG 검사항목"). sm 아래에서는 "감점 내역"·"검사항목"을 빼고("접근성 5건 · KWCAG 위반 3개 · 성능 4건") 좌우 여백을 10px로 줄여 세 탭이 한 줄에 들어온다. 현재 탭은 `ink` 테두리 상자와 700, 나머지는 `ink-muted`이고 hover에서 밑줄. 탭과 펼친 행은 search params라 링크로 같은 화면이 열린다
- **건너뛰기 링크:** 포커스를 받으면 왼쪽 위에 `paper` 상자로 나타난다

### Chips
- **코드 조각:** `ink` 7% 바탕, 2px, 좌우 4px, 0.88em 고정폭
- **단축키 표시:** 1px `ink` 테두리, 2px, 11px. 합계 행 옆 "항목에서 J/K로 이동" 하나
- **예시 표시:** 1px `rule` 테두리, 2px, 좌우 6px·위아래 1px, 12px 600 `ink-muted`. 실제 측정이 아닌 표본 데이터임을 알린다. 측정 요청 화면의 예시 장부 위에서 출처 줄(주소 · 측정 일시, 12px `ink-soft`) 앞에 붙는다

### 감점 장부 (Signature Component)
시그니처다. 열은 순번 · 적요 · KWCAG · 위반 요소 · 감점 · 잔액. 성능 탭은 KWCAG·위반 요소 대신 측정값 열 하나다.
- **KWCAG 칸:** 이은 검사항목 번호(`clause` 500, 13px)를 매핑 순서(주된 검사항목이 앞, 예: `link-name`은 6.4.3 · 5.1.1)로 모두 적고, 참고 관계면 번호 뒤에 "참고"(`ink-soft`)를 붙인다. 이은 검사항목이 없으면 "대응 항목 없음", 매핑에 없는 audit이면 "매핑에 없음"(`ink-soft`). audit ID는 펼친 상세 맨 위 한 줄("Lighthouse audit `link-name`", 12px `ink-soft`)로 옮겼다
- **시작 행:** "만점에서 시작", 잔액 `100.0`, 흐린 잉크
- **감점 행:** 적요가 펼침 버튼(왼쪽 꺾쇠가 펼치면 90° 돈다). 감점 `debit` 700, 잔액 `ink` 700. 감점은 최대잔여법으로 소수 첫째 자리에 맞춰 합계가 정확히 100 − 점수다. 맞추느라 옮긴 점수가 있으면 장부 아래 몇 점을 옮겼는지 적는다
- **합계 행:** 위아래 2px `ink`, 800, 잔액은 합계 잔액 글자. 성능 탭은 통과한 지표의 값을 이 행 아래에 적어 다섯 지표가 모두 화면에 남는다
- **펼친 행:** 제목 행과 상세 행을 함께 `paper-open`으로 칠한다. 상세는 설명, 요소(selector는 `clause` 600, snippet 상자, 처음 10개 뒤 "더 보기"), details 표 순서다. 요소 목록의 이름은 접근성 탭이 "위반 요소", 성능 탭이 "관련 요소"(LCP 분석·LCP 요청 탐색은 "LCP 요소")다. 성능 audit의 요소는 고칠 대상이 아니라서다. axe의 설명문은 한국어 소제목("다음을 모두 고치세요") 아래 영어 조건을 글머리표로 나열한다
- **지표 행의 원인 목록:** 성능 지표 행을 펼치면 설명 아래에 "LCP에 영향을 준 항목 N개" 목록이 온다. 항목은 펼침 버튼 한 줄로 왼쪽에 제목과 그 아래 displayValue(`ink-soft` 12px), 오른쪽에 줄일 수 있는 양("8,650밀리초 단축 가능", `ink` 600)을 둔다. 양을 추정하지 않은 항목은 "단축량 추정 없음"(`ink-soft`)이고 displayValue를 두지 않는다. displayValue는 audit 전체 기준이라 다른 지표의 절감량("예상 절감 시간: 1,860밀리초")일 수 있어 "단축량 추정 없음"과 어긋나 보이기 때문이다. 단축량은 점수가 아니므로 `debit`을 쓰지 않는다. 항목을 펼치면 그 audit의 상세가 왼쪽으로 한 칸 들여 같은 지면에 열리고, 그 안의 소제목은 한 단계 아래(h4)다
- **측정 중 행:** "측정 중"과 경과 시간, "보통 1~3분". 폴링하다 같은 자리에서 결과로 바뀐다
- **실패 행:** `debit-wash` 바탕, "측정 실패"(`debit`), 원인 코드의 한국어 설명, 코드, "다시 측정"
- **단위:** 앱이 만드는 칸의 단위는 Lighthouse 한국어 displayValue를 따른다(`1,234밀리초`, `12.3KiB`, 숫자와 단위 사이 공백 없음)
- **키보드:** 장부 행의 펼침 버튼에 포커스가 있을 때만 J/K로 다음·이전 감점 항목을 펼치고 포커스를 옮긴다. 장부 밖이나 펼친 상세 안(원인 목록 등)에서 누른 글자는 단축키로 잡지 않는다(WCAG 2.1.4)

### KWCAG 검사항목 표 (리포트의 KWCAG 탭)
장부와 같은 칸과 괘선의 표로 검사항목 33개를 원문 순서로 모두 그린다. 장부가 아니므로 감점·잔액 열과 찍힘 움직임이 없다. 한 audit이 여러 검사항목에 이어지기도 해서 검사항목별 감점은 합하지 않는다.
- **머리 블록:** 상태 요약 한 줄(14px, "위반 3 · 확인 권장 1 · …", 건수 700, 위반은 0이어도 적고 나머지는 있는 상태만. 구절마다 줄바꿈 없이 묶고 가운뎃점은 앞 구절 끝에 붙인다), 자동 검사의 한계 한 줄과 판 정보 한 줄(12px `ink-soft`). 측정의 Lighthouse 메이저가 매핑과 다르면 13px `ink` 한 줄로 알린다
- **열:** 번호(`clause` 500, tabular) · 검사항목(펼침 버튼) · 상태(줄바꿈 없음) · 발견 요소(실패한 audit의 위반 요소 합, sm 아래에서 접고 이름 아래 줄로). 요소를 남기지 않은 실패 audit이 섞이면 "18 이상", 모두 그렇다면 "—"다. 측정 중·실패에는 같은 열에 장부와 같은 상태 행을 둔다
- **묶음 행:** 원칙은 행 묶음 제목(13px 700, 아래 `rule` 괘선, 위 24px), 지침은 12px `ink-muted` 한 줄
- **상태 글자:** 위반(`ink` 700), 확인 권장·판정 못 함(`ink` 600), 발견 없음·해당 요소 없음(`ink-muted`), 자동 검사 안 함(`ink-soft`). 색을 더하지 않고 굵기와 농도로만 나눈다. 적색은 감점에만 쓴다
- **펼친 행:** 장부처럼 `paper-open`. 요구 사항(원문)과 자동 검사가 확인하는 범위를 이름표·값으로 두고(범위가 없으면 "직접 점검해야 하는 검사항목"), 그 아래 이은 audit 목록을 위반으로 세는 것 · 참고 · Lighthouse의 직접 확인 안내 세 묶음으로 나눈다. 목록 항목은 지표 행의 원인 목록과 같은 모양(왼쪽 제목, 오른쪽 결과 "실패 · 요소 18개")이고, 펼치면 "Lighthouse audit `id` · 근거"와 그 audit의 상세가 한 칸 들여 열린다
- **이은 검사항목이 없는 audit:** 표 아래 48px 띄워 Title 구역. 실패·오류와 매핑에 없는 것만 같은 목록 모양으로 적고 나머지는 건수만 적는다
- **포커스:** 장부의 번호 링크로 들어올 때만 펼친 검사항목의 버튼으로 포커스를 옮긴다(누른 링크가 사라지므로). 공유 링크를 처음 열거나 뒤로·앞으로 가서 열 때는 접근성 탭의 펼친 행처럼 포커스를 옮기지 않는다
- **말:** "준수·통과·인증"을 쓰지 않는다. 위반이 없으면 "발견 없음"이고, 통과한 audit은 "문제 없음"이다. 검사항목 이름(원문)에 든 "준수"는 그대로 둔다

### 최근 측정 표 (측정 요청 화면)
로그인한 사람의 오른쪽 단 맨 위. Title "최근 측정 4건", 13px `ink-muted` 안내 한 줄, 장부와 같은 칸과 괘선의 표(주소 · 요청 시각 · 접근성 · 성능 · 지우기).
- **주소:** `ink` 500 링크, hover에서 밑줄. md 아래에서는 요청 시각 열을 접고 주소 아래 12px `ink-soft`로 옮긴다
- **결과:** 점수 700과 등급 글자. 점수가 null이면 "점수 없음". 측정 중은 `ink-muted`, 측정 실패는 `debit` 12px 600이고 이유는 주소 아래 12px `ink-soft`로 적는다
- **지우기:** 12px 밑줄 글자 버튼. 지우면 다음 줄의 주소(없으면 앞 줄, 그것도 없으면 제목)로 포커스를 옮긴다. 되묻지 않는다. 목록에서만 빠지기 때문이다
- **기록 없음·불러오기 실패:** 없으면 표 머리 아래 한 줄("기록에 남은 측정이 없습니다", 모두 지운 경우에도 맞게). 안내 한 줄은 0건이어도 둔다. 실패하면 표 대신 한 줄과 테두리 버튼 "다시 불러오기"
- **예시 장부:** 기록이 있으면 제목만 남기고 접는다. 제목이 꺾쇠가 붙은 펼침 버튼이 된다

### 계정 화면
- **로그인 (`/login`):** 측정 요청 화면의 왼쪽 단과 같은 자리(최대 380px)에 Headline "로그인", 13px `ink-muted` 설명, 오류가 있으면 `debit` 13px 한 줄(`role="alert"`), 공급자 버튼. 가운데 띄운 카드로 만들지 않는다
- **계정 (`/account`):** 같은 자리(최대 480px)에 Headline "계정", 위아래 `rule` 괘선의 이름표·값 목록(이름표 13px `ink-muted`, 이름 600), 로그아웃 버튼, 그 아래 48px 띄워 Title "계정 삭제"와 설명, 삭제 버튼

### 점수 칸
카테고리마다 이름과 등급 글자를 한 줄에, 그 아래 Display 점수와 `/100`, 그 아래 "감점 5건 · 통과 25개". 접근성은 그 아래에 KWCAG 탭으로 가는 13px `clause` 밑줄 링크("KWCAG 위반 3개 항목 · 확인 권장 1개", 판정 못 한 검사항목이 있으면 위반 다음에 "판정 못 함 1개". 구절 단위로만 줄을 바꾼다)와 자동 검사의 한계 한 줄(12px `ink-soft`, "자동 검사는 33개 검사항목 중 16개만 일부 확인합니다")을 둔다. 점수가 높아도 자동 검사가 닿지 않는 검사항목이 많다는 것을 점수 바로 옆에서 알린다. 점수가 null이면 0처럼 보이지 않게 "점수 없음"을 적는다. 측정 중·실패에는 점수 대신 한 줄 안내만 둔다.

### 움직임
움직임은 하나뿐이다. 측정 중이던 화면에서 측정이 끝나 장부가 찍히는 순간에만, 행마다 `clause` 5% 농도(`color-mix`)의 바탕이 위에서부터 60ms 간격으로 찍혔다가 900ms에 걸쳐 빠진다(`ease-out-expo`). 글자는 처음부터 보이고 배경만 움직인다. 최고 농도 0.05는 옅은 잉크(12px) 글자의 4.5:1 대비가 정한 상한이다. 이미 끝난 리포트를 열거나 탭을 바꿀 때는 찍지 않는다. `prefers-reduced-motion`에서는 없다. 펼침 꺾쇠의 200ms 회전 말고 다른 전환은 두지 않는다.

## Do's and Don'ts

### Do:
- **Do** 색은 `@theme` 토큰으로만 쓰고, 감점은 `debit`, 조항과 링크는 `clause`, 나머지 글자는 `ink` 세 농도로 쓴다.
- **Do** 등급 색 옆에 항상 등급 글자(좋음·보통·나쁨)를 둔다. 구간은 0–49 / 50–89 / 90–100.
- **Do** 숫자 열은 오른쪽 정렬·줄바꿈 없음·tabular-nums로 두고, 감점은 `−` 기호와 소수 첫째 자리로 적는다.
- **Do** 표는 `table-layout: fixed`로 열 머리에 너비를 주고, 좁은 화면에서는 열을 한 칸씩 너비 0으로 접고 값은 적요 아래 줄로 옮겨 보여 준다.
- **Do** 측정 중·실패·완료에서 같은 탭과 열을 그려 상태가 바뀌어도 격자를 그대로 둔다.
- **Do** 펼친 행은 제목 행과 상세 행을 함께 `paper-open`으로 칠한다.
- **Do** 앱이 만드는 단위는 Lighthouse 한국어 표기(`밀리초`, 붙여 쓴 `KiB`)를 따른다.
- **Do** 새 움직임이 필요하면 배경만 움직이고 `prefers-reduced-motion`을 지킨다.

### Don't:
- **Don't** 원형 게이지, 신호등 색 점, 색만 칠한 등급 표시로 Lighthouse 리포트를 흉내 내지 않는다.
- **Don't** 통장 무늬, 종이 질감, 장식 그림을 넣지 않는다. 세계관은 색과 괘선과 숫자 정렬로만 낸다.
- **Don't** 카드와 그림자로 층을 만들지 않는다. 떠서 덮는 요소만 그림자를 쓴다.
- **Don't** 잉크 세 가지 밖의 강조색이나 새 괘선 종류를 만들지 않는다.
- **Don't** 좁은 화면에서 열을 `display: none`으로 빼지 않는다. 펼친 행의 `colSpan`이 열 수보다 커져 열이 밀린다.
- **Don't** 아직 없는 기능(추이, 지난 측정 대비 증감)을 내비나 빈 자리로 미리 띄우지 않는다.
- **Don't** KWCAG 결과에 "준수·통과·인증"이라는 말을 쓰거나 위반 없는 검사항목을 초록 등 색으로 칠해 합격처럼 보이게 하지 않는다. 자동 검사는 일부만 확인한다.
