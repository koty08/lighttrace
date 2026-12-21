# @lighttrace/kwcag

KWCAG 검사항목 목록과 Lighthouse 접근성 audit 매핑이다. api가 리포트를 조회할 때 이 데이터로 검사항목별 결과를 계산하고(`docs/architecture.md` 4.12), worker 테스트가 설치된 Lighthouse와 이 데이터가 맞는지 확인한다.

| 파일 | 내용 |
| --- | --- |
| `data/kwcag-2.2.json` | KWCAG 2.2의 원칙 4개, 지침 14개, 검사항목 33개. 이름과 요구 문장은 원문 그대로다. `automatedScope`는 자동 검사가 확인하는 범위를 우리가 쓴 문장이다 |
| `data/lighthouse-13.json` | Lighthouse 13의 접근성 auditRef 76개 전부. 직접 쓴 제목, axe 태그 스냅샷, 이은 검사항목과 근거 |
| `schemas/*.schema.json` | 두 파일의 JSON Schema |

## 출처

- KWCAG 2.2: 국립전파연구원 방송통신표준 목록의 KS X OT0003(2022-12-28 개정)
  - 목록: https://www.rra.go.kr/ko/reference/kcsList_view.do?nb_seq=5247&nb_type=6
  - 첨부 원문: `(KS X OT0003) 한국형웹콘텐츠접근성지침2.2.docx`
  - 검사항목 번호는 원문 그대로 5.1.1~8.2.1이다. 본문이 5절부터 시작한다. 흔히 보는 1.1.1 번호는 원문의 번호가 아니다
  - 원문은 WCAG 2.1을 바탕으로 레벨 A를 중심에 둔다. 다만 검사항목과 WCAG 성공기준의 대응표는 없다(부속서 A는 WCAG 2.1 성공기준을 설명할 뿐이다). 그래서 아래 기준으로 우리가 판단했다
- Lighthouse 접근성 audit: 설치된 `lighthouse`의 `core/config/default-config.js`(accessibility 카테고리의 auditRefs)
- axe 태그: Lighthouse가 쓰는 `axe-core`의 `getRules()`. Lighthouse 접근성 audit은 대부분 같은 이름의 axe 규칙을 실행한다

## 매핑 기준

audit 하나를 검사항목 여러 개에 이을 수 있다. 이을 때마다 `relation`과 `basis`(근거)를 적는다.

- `violation`: 그 audit이 실패하면 검사항목 위반으로 센다
  - axe 규칙의 WCAG 성공기준 태그가 검사항목과 같은 요구를 다룰 때
  - 또는 KWCAG 해설이 그 검사를 요구로 명시할 때. 예: 8.1.1 해설의 "id 속성값 중복 선언 금지" → `duplicate-id-aria`, 6.4.2 해설의 "프레임 제목" → `frame-title`
- `related`: 실패하면 그 검사항목을 확인해 보라고 권한다. 위반으로 세지 않는다
  - axe best-practice 규칙과 experimental 규칙. 예: KWCAG 해설이 건너뛰기 링크를 명시하므로 `skip-link` → 6.4.1
  - 레벨 AAA 규칙(`identical-links-same-purpose`)
  - Lighthouse가 직접 확인하라고 안내하는 manual audit(`axeTags: null`). 점수가 없어 검사항목의 결과에는 영향이 없고, 직접 점검할 단서로만 보여 준다
- 대응 검사항목이 없는 audit은 `items: []`로 두고 `note`에 이유를 적는다. 지금은 `meta-viewport`(WCAG 1.4.4), `valid-lang`(3.1.2), `autocomplete-valid`(1.3.5), `accesskeys`, `landmark-one-main`이다. 감점은 있지만 KWCAG 검사항목으로는 세지 않는다

### 자동 검사가 닿는 범위

- 통과·실패를 내는 axe audit이 이어진 검사항목은 33개 중 16개다: 5.1.1, 5.2.1, 5.3.1, 5.4.1, 5.4.3, 6.1.2, 6.1.3, 6.2.1, 6.4.1, 6.4.2, 6.4.3, 6.5.3, 7.1.1, 7.3.2, 8.1.1, 8.2.1
  - 이 수는 관계(`violation`·`related`)와 Lighthouse 가중치를 따지지 않고 센다. 검사항목에 `automatedScope`가 있다는 것은 "자동 검사가 일부라도 들여다본다"는 뜻이지, 위반을 셀 수 있다는 뜻이 아니다
  - 6.1.2는 `related`(`tabindex`, best-practice)로만 이어져 있다. 그 audit이 실패하면 위반이 아니라 확인 권장으로 보여 준다. 위반이 없다는 것도 "위반 0건"이 아니라 "자동 검사에서 발견 없음"으로 적는다
  - 6.5.3의 `label-content-name-mismatch`는 통과·실패를 내지만 Lighthouse 가중치가 0이라 점수에는 들어가지 않는다
  - 이 16개도 일부만 확인한다. 예를 들어 5.1.1은 대체 텍스트가 있는지만 보고, 그 내용이 적절한지는 보지 못한다. 확인하는 범위는 검사항목의 `automatedScope`에 적는다
- 나머지 17개는 자동 검사가 전혀 닿지 않는다: 5.3.2, 5.3.3, 5.4.2, 5.4.4, 6.1.1, 6.1.4, 6.2.2, 6.3.1, 6.4.4, 6.5.1, 6.5.2, 6.5.4, 7.2.1, 7.2.2, 7.3.1, 7.3.3, 7.3.4
- 따라서 Lighthouse 접근성 점수가 높거나 위반이 없어도 KWCAG를 지켰다는 뜻이 아니다. 화면에서 "준수·통과·인증"이라는 말을 쓰지 않는 이유다
- 기준이 다른 검사항목:
  - 6.1.3: `target-size`는 WCAG 2.5.8의 24×24 CSS 픽셀 기준이고, KWCAG 해설은 대각선 6.0mm를 권한다
  - 8.1.1: Lighthouse는 브라우저가 고친 뒤의 DOM을 검사하므로, 태그의 열고 닫음과 속성 중복 같은 문법 오류는 보지 못한다
  - 6.5.3·5.3.1: `label-content-name-mismatch`(6.5.3 위반), `td-has-header`·`table-fake-caption`(5.3.1 참고)은 Lighthouse의 hidden 그룹이라 worker가 위반 요소를 버리고 결과만 남는다. 감점 장부와 개선 제안에도 나오지 않으므로, 실패하면 검사항목 보기에서만 보인다

## 직접 쓴 제목

- 접근성 audit의 화면 제목은 Lighthouse 한국어 번역 대신 `title`을 쓴다
  - Lighthouse 번역에는 오역(caption → "자막", "속성 `autocomplete`개가")과 용어 혼용(accessible name → "접근 가능한/액세스 가능한/접근성을 위한 이름")이 있다
  - Lighthouse는 통과·실패마다 문장이 달라 장부와 검사항목 보기에서 같은 audit이 다르게 읽힌다
- 쓰는 법
  - KWCAG 검사항목 이름처럼 규칙 형태의 명사구로 쓴다(예: "이미지의 대체 텍스트(`alt`) 제공", "빈 제목 요소 금지"). 통과·실패에 관계없이 하나다
  - accessible name은 "이름"으로 통일한다
  - 코드는 백틱으로 감싼다(화면이 코드 조각으로 그린다)
- 설명(`description`)은 Lighthouse 것을 그대로 쓴다. 자세히 알아보기 링크가 들어 있다

## 고치는 법

1. JSON을 고친다. 매핑이나 제목을 바꿨으면 `revision`을 고친 날로 바꾼다. 리포트가 이 판을 보여 준다
2. `pnpm --filter @lighttrace/kwcag test`로 스키마와 서로 가리키는 ID를 확인한다
   - 검사항목 ID가 실제로 있는지, 33개가 다 있는지
   - best-practice·experimental·AAA 규칙과 manual audit에 `violation`이 없는지
   - `automatedScope`가 axe audit이 닿는 검사항목에만 있는지
3. api는 리포트를 조회할 때 계산하므로, 고친 매핑은 이미 저장된 측정에도 바로 적용된다

## Lighthouse를 올릴 때

worker의 `test/kwcag-mapping.test.ts`가 설치된 Lighthouse를 이 매핑과 비교한다.

- 접근성 auditRef가 늘거나 줄면 실패하고, 추가된 audit과 빠진 audit을 알려 준다
- axe 규칙의 WCAG 태그가 바뀌면 실패하고, audit마다 이전 태그와 새 태그를 알려 준다
- 메이저 버전이 바뀌면(`lighthouse-13.json` → 14) 실패한다

실패하면 다음을 한다.

1. 추가된 audit은 제목을 쓰고 위 기준으로 이은 뒤 `axeTags`를 적는다. 빠진 audit은 지운다
2. 태그가 바뀐 audit은 판단을 다시 하고 `axeTags`를 고친다
3. `lighthouse`, `axeCore`, `revision`을 고친다
4. 메이저가 바뀌면 `lighthouse-<메이저>.json`을 새로 만들고 api가 읽는 파일(`KwcagCatalog.MAPPING_RESOURCE`)을 바꾼다. 이전 메이저로 잰 측정은 리포트가 "매핑과 다른 Lighthouse로 잰 측정"이라고 알린다
