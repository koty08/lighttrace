// audit.request를 하나씩(prefetch 1) 받아 측정하고 audit.result로 발행한다.
// 큐·exchange는 api가 선언한다. worker는 선언하지 않고, 큐가 생길 때까지 재시도하며 기다린다.
import { setTimeout as sleep } from "node:timers/promises";
import amqp, { type ChannelModel, type ConfirmChannel, type ConsumeMessage } from "amqplib";
import { InvalidMessageError, assertAuditResult, parseAuditRequest } from "../messages.js";
import type { AuditRequestV1, AuditResultV1 } from "../messages.js";

export const EXCHANGE = "audit";
export const REQUEST_QUEUE = "audit.request";
export const RESULT_ROUTING_KEY = "audit.result";

/**
 * 측정 1건을 실행해 발행할 결과(SUCCESS 또는 FAILED)를 돌려준다. 측정 실패는 FAILED 결과로 돌려주고,
 * 던지는 것은 처리 자체를 못 한 경우뿐이다 (그 작업은 audit.dlq로 간다)
 */
export type AuditHandler = (request: AuditRequestV1) => Promise<AuditResultV1>;

export interface Consumer {
  /** 새 작업 받기를 멈추고, 진행 중인 측정이 끝나기를 기다린 뒤 연결을 닫는다 */
  stop(): Promise<void>;
}

async function connectWithRetry(
  url: string,
): Promise<{ conn: ChannelModel; channel: ConfirmChannel }> {
  for (let attempt = 1; ; attempt++) {
    let conn: ChannelModel | undefined;
    try {
      conn = await amqp.connect(url);
      const channel = await conn.createConfirmChannel();
      // 리스너가 없으면 서버가 채널을 닫을 때의 error 이벤트가 프로세스를 죽인다. 원인은 아래 await가 reject로도 알려 준다
      channel.on("error", (err: Error) => console.error("[worker] 채널 오류:", err.message));
      // 큐가 없으면 채널이 닫히며 예외가 난다 (api가 아직 큐를 선언하지 않은 경우)
      await channel.checkQueue(REQUEST_QUEUE);
      await channel.checkExchange(EXCHANGE);
      return { conn, channel };
    } catch (e) {
      await conn?.close().catch(() => {});
      const delay = Math.min(1000 * 2 ** (attempt - 1), 30_000);
      console.warn(
        `[worker] RabbitMQ 준비 안 됨 (${attempt}회째: ${(e as Error).message}). ${delay}ms 후 재시도`,
      );
      await sleep(delay);
    }
  }
}

function publish(channel: ConfirmChannel, result: AuditResultV1): Promise<void> {
  assertAuditResult(result);
  channel.publish(EXCHANGE, RESULT_ROUTING_KEY, Buffer.from(JSON.stringify(result)), {
    contentType: "application/json",
    contentEncoding: "utf-8",
    persistent: true,
  });
  return channel.waitForConfirms();
}

export async function startConsumer(url: string, handle: AuditHandler): Promise<Consumer> {
  const { conn, channel } = await connectWithRetry(url);
  let stopping = false;
  let inFlight: Promise<void> = Promise.resolve();

  conn.on("error", (err: Error) => console.error("[worker] RabbitMQ 연결 오류:", err.message));
  // 연결이나 채널이 끊기면 ack하지 못한 작업은 브로커가 다시 넣어 준다. 재연결 대신 프로세스를 끝내고 재시작에 맡긴다
  const exitOnClose = (what: string) => () => {
    if (stopping) return;
    console.error(`[worker] RabbitMQ ${what}이 닫혔습니다. 종료합니다`);
    process.exit(1);
  };
  conn.on("close", exitOnClose("연결"));
  channel.on("close", exitOnClose("채널"));

  async function onMessage(msg: ConsumeMessage): Promise<void> {
    let request: AuditRequestV1;
    try {
      request = parseAuditRequest(msg.content.toString("utf8"));
    } catch (e) {
      if (!(e instanceof InvalidMessageError)) throw e;
      console.error(`[worker] 잘못된 작업을 audit.dlq로 보냅니다: ${e.message}`);
      channel.nack(msg, false, false);
      return;
    }

    const started = Date.now();
    console.log(`[worker] 측정 시작 jobId=${request.jobId} url=${request.url}`);
    let result: AuditResultV1;
    try {
      result = await handle(request);
    } catch (e) {
      // 측정 실패는 handler가 FAILED 결과로 돌려주므로, 여기 오는 것은 예상하지 못한 오류다. 다시 넣지 않고 audit.dlq로 보낸다
      console.error(`[worker] 작업을 처리하지 못했습니다 jobId=${request.jobId}:`, e);
      channel.nack(msg, false, false);
      return;
    }

    await publish(channel, result);
    channel.ack(msg);
    console.log(
      `[worker] 측정 완료 jobId=${request.jobId} status=${result.status} (${Date.now() - started}ms)`,
    );
  }

  await channel.prefetch(1);
  const { consumerTag } = await channel.consume(
    REQUEST_QUEUE,
    (msg) => {
      // 브로커가 소비를 취소하면 null이 온다 (큐 삭제 등)
      if (msg === null) {
        console.error("[worker] 브로커가 소비를 취소했습니다. 종료합니다");
        process.exit(1);
      }
      inFlight = onMessage(msg).catch((e: unknown) => {
        // 결과 발행 실패 등. ack하지 않은 채 연결을 닫으면 작업이 큐로 돌아간다.
        // 계속 실패해도 audit.request의 delivery-limit을 넘으면 audit.dlq로 가므로 무한히 반복되지 않는다
        console.error("[worker] 작업 처리 중 오류. 종료합니다:", e);
        process.exit(1);
      });
    },
    { noAck: false },
  );
  console.log(`[worker] consuming ${REQUEST_QUEUE}`);

  return {
    async stop() {
      stopping = true;
      await channel.cancel(consumerTag);
      await inFlight;
      await channel.close();
      await conn.close();
    },
  };
}
