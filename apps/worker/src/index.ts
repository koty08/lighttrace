// 워커 진입점. audit.request를 소비해 Lighthouse로 측정하고 audit.result로 결과를 발행한다.
import { measure } from "./audit/measure.js";
import { loadEnv } from "./config/env.js";
import { runAudit } from "./lighthouse/run-audit.js";
import { startConsumer } from "./queue/consumer.js";

const env = loadEnv();

console.log(`[worker] 시작 (pid ${process.pid}, node ${process.version})`);

const consumer = await startConsumer(env.amqpUrl, (request) =>
  measure(request, {
    runAudit: (url, categories) => runAudit(url, categories, env.auditTimeoutMs),
  }),
);

async function shutdown(signal: NodeJS.Signals): Promise<void> {
  console.log(`[worker] ${signal} 수신, 진행 중인 측정을 마치고 종료합니다`);
  try {
    await consumer.stop();
    process.exit(0);
  } catch (e) {
    console.error("[worker] 종료 중 오류:", e);
    process.exit(1);
  }
}

process.once("SIGINT", (signal) => void shutdown(signal));
process.once("SIGTERM", (signal) => void shutdown(signal));
