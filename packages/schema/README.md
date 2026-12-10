# @lighttrace/schema

`apps/api`와 `apps/worker`가 RabbitMQ로 주고받는 메시지의 JSON Schema(draft 2020-12). 두 앱 사이의 유일한 계약이다.

| 큐              | 발행   | 소비   | 스키마                                 |
| --------------- | ------ | ------ | -------------------------------------- |
| `audit.request` | api    | worker | `schemas/audit.request.v1.schema.json` |
| `audit.result`  | worker | api    | `schemas/audit.result.v1.schema.json`  |

## 버전 규칙

- 메시지의 `version` 필드는 스키마 파일의 버전과 같다 (`const`)
- 형식을 바꿀 때는 기존 파일을 고치지 않고 `*.v2.schema.json`을 새로 만들고 `version`을 올린다
- 두 앱이 모두 새 버전으로 옮겨갈 때까지 이전 버전 파일을 지우지 않는다
- 모든 객체는 `additionalProperties: false`다. 필드를 하나 추가하는 것도 형식 변경이다

## 형식은 그대로인 의미 변화

v1 파일은 고치지 않으므로, 스키마의 설명(`description`)과 달라진 의미를 여기에 적는다.

- `audit.result`의 `status: FAILED`: 스키마 설명은 "재시도해도 소용없는 실패만 FAILED"지만, worker가 같은 작업 안에서 3회 실행해도 실패하면 FAILED를 보낸다. `audit.dlq`로는 처리하지 못한 메시지만 간다 (`docs/architecture.md` 4.9)

## 예시와 테스트

`examples/<메시지>/valid`는 스키마를 통과해야 하고, `examples/<메시지>/invalid`는 통과하지 못해야 한다.
스키마를 바꾸면 예시도 함께 추가한다.

```sh
pnpm --filter @lighttrace/schema test
```
