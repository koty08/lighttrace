---
paths:
  - "apps/worker/**/*"
---

# 측정 워커 규칙

- RabbitMQ 소비자는 `prefetch(1)` + 수동 ack로 동작한다. 측정이 끝나고 결과 발행에 성공한 뒤에만 ack한다
- 큐·exchange는 선언하지 않는다 (api의 AMQP 설정이 선언한다). `checkQueue`로 확인만 하고, 없으면 재시도한다
- 결과 메시지는 발행 전에 `packages/schema`의 스키마로 검증한다 (`src/messages.ts`)
- Lighthouse 실행에는 항상 타임아웃을 건다. 타임아웃 시 Chrome 프로세스를 확실히 종료한다
- 한 워커 프로세스는 동시에 측정 하나만 실행한다 (동시 실행 시 성능 점수가 왜곡됨)
- 성능 점수는 같은 설정으로 3회 측정해 중앙값을 저장한다. throttling 설정은 `src/config`의 기본값만 사용한다
- 측정 전 URL 검사: http/https만 허용, localhost·사설 IP 대역·링크 로컬(169.254.0.0/16) 차단, 리다이렉트 후 최종 주소도 다시 검사
