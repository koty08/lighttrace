// Chrome을 띄워 Lighthouse를 한 번 실행한다. 제한 시간을 넘기거나 실패해도 Chrome은 반드시 종료한다.
import { launch } from "chrome-launcher";
import lighthouse, { type Result } from "lighthouse";
import { baseLighthouseFlags, chromeFlags } from "../config/lighthouse.js";
import type { Category } from "../messages.js";

/**
 * 측정 실패. code는 audit.result의 error.code로 그대로 나간다 (`^[A-Z][A-Z0-9_]*$`).
 * retryable이 false면 다시 실행해도 결과가 같다는 뜻이라 재시도 없이 바로 FAILED로 끝낸다.
 */
export class AuditFailedError extends Error {
  constructor(
    readonly code: string,
    message: string,
    readonly retryable = true,
  ) {
    super(message);
    this.name = "AuditFailedError";
  }
}

export async function runAudit(
  url: string,
  categories: readonly Category[],
  timeoutMs: number,
): Promise<Result> {
  const chrome = await launch({ chromeFlags });
  let timer: NodeJS.Timeout | undefined;
  try {
    const timeout = new Promise<never>((_, reject) => {
      timer = setTimeout(
        () =>
          reject(new AuditFailedError("TIMEOUT", `측정이 ${timeoutMs}ms 안에 끝나지 않았습니다`)),
        timeoutMs,
      );
    });
    const run = lighthouse(url, {
      ...baseLighthouseFlags,
      port: chrome.port,
      onlyCategories: [...categories],
    });
    // 타임아웃이 먼저 나면 Chrome을 죽인 뒤 run이 늦게 reject되므로, 처리되지 않은 rejection이 되지 않게 막아 둔다
    run.catch(() => {});
    const result = await Promise.race([run, timeout]);
    if (!result) {
      throw new AuditFailedError("NO_RESULT", "Lighthouse가 결과를 돌려주지 않았습니다");
    }
    const { lhr } = result;
    if (lhr.runtimeError) {
      throw new AuditFailedError(lhr.runtimeError.code, lhr.runtimeError.message);
    }
    return lhr;
  } finally {
    clearTimeout(timer);
    // 타임아웃으로 빠져나온 경우에도 Lighthouse가 붙잡고 있던 Chrome을 끝낸다
    chrome.kill();
  }
}
