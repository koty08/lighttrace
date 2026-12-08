// 워커 진입점. 1단계에서는 프로세스 수명 주기만 둔다.
// RabbitMQ 소비(prefetch 1, 수동 ack)와 Lighthouse 실행은 2단계에서 추가한다.

function shutdown(signal: NodeJS.Signals): void {
  console.log(`[worker] ${signal} 수신, 종료합니다`);
  process.exit(0);
}

process.once("SIGINT", shutdown);
process.once("SIGTERM", shutdown);

console.log(`[worker] 시작 (pid ${process.pid}, node ${process.version})`);

// 큐 연결이 생기기 전까지 이벤트 루프가 비어 바로 끝나지 않도록 붙잡아 둔다
setInterval(() => {}, 1 << 30);
