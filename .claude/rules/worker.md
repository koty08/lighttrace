---
paths:
  - "apps/worker/**/*"
---

# 측정 워커 규칙

- RabbitMQ 소비자는 `prefetch(1)` + 수동 ack로 동작한다. 측정이 끝나고 결과 발행에 성공한 뒤에만 ack한다
- 큐·exchange는 선언하지 않는다 (api의 AMQP 설정이 선언한다). `checkQueue`로 확인만 하고, 없으면 재시도한다
- 결과 메시지는 발행 전에 `packages/schema`의 스키마로 검증한다 (`src/messages.ts`)
- Lighthouse 실행에는 항상 타임아웃을 건다. 타임아웃 시 Chrome 프로세스를 확실히 종료한다
- 측정 실패는 `src/audit/measure.ts`가 같은 작업 안에서 재시도하고, 3회 실패하면 마지막 원인을 담은 FAILED 결과를 발행한다. 다시 실행해도 같은 실패는 `AuditFailedError`의 `retryable`을 false로 던져 바로 FAILED로 보낸다
- `nack(requeue=false)`(→ `audit.dlq`)는 형식이 잘못된 메시지나 예상하지 못한 오류처럼 처리 자체를 못 한 경우에만 쓴다
- 한 워커 프로세스는 동시에 측정 하나만 실행한다 (동시 실행 시 성능 점수가 왜곡됨)
- 성능 점수는 같은 설정으로 3회(`AUDIT_RUNS`) 측정해 성능 점수가 가운데인 실행의 점수와 LHR을 함께 저장한다 (`src/lighthouse/median-run.ts`). 카테고리별로 따로 중앙값을 내지 않는다. performance를 요청하지 않으면 1회만 잰다. throttling 설정은 `src/config`의 기본값만 사용한다
- LHR을 자를 때 hidden 그룹 audit의 details(filmstrip·스크린샷 등)는 버린다 (`src/lighthouse/to-result.ts`, docs/architecture.md 4.7)
- 측정 전 URL 검사: http/https만 허용, localhost·사설 IP 대역·링크 로컬(169.254.0.0/16) 차단, 리다이렉트 후 최종 주소도 다시 검사 (`src/url/url-guard.ts`, `measure`가 실행마다 호출). 차단 기준은 api의 `PublicUrlPolicy`와 같게 유지한다
