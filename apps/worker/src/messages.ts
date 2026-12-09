// 큐 메시지 타입과 검증기. 형식의 기준은 packages/schema의 JSON Schema다.
import requestSchema from "@lighttrace/schema/audit.request.v1.schema.json" with { type: "json" };
import resultSchema from "@lighttrace/schema/audit.result.v1.schema.json" with { type: "json" };
import { Ajv2020, type ErrorObject } from "ajv/dist/2020.js";
import addFormatsModule from "ajv-formats";

// ajv-formats는 CommonJS라 NodeNext에서는 default import가 module.exports가 된다
const addFormats = addFormatsModule.default;

export const CATEGORIES = ["performance", "accessibility", "best-practices", "seo"] as const;
export type Category = (typeof CATEGORIES)[number];

export interface AuditRequestV1 {
  version: 1;
  jobId: string;
  url: string;
  categories: Category[];
  requestedAt: string;
}

export type AuditResultV1 =
  | {
      version: 1;
      jobId: string;
      status: "SUCCESS";
      scores: Partial<Record<Category, number | null>>;
      lhr?: Record<string, unknown>;
      measuredAt: string;
    }
  | {
      version: 1;
      jobId: string;
      status: "FAILED";
      error: { code: string; message: string };
      measuredAt: string;
    };

const ajv = new Ajv2020({ strict: true, allErrors: true });
addFormats(ajv);

const validateRequest = ajv.compile<AuditRequestV1>(requestSchema);
const validateResult = ajv.compile<AuditResultV1>(resultSchema);

export class InvalidMessageError extends Error {
  constructor(
    readonly messageType: string,
    readonly errors: ErrorObject[],
  ) {
    super(`${messageType} 형식이 맞지 않습니다: ${ajv.errorsText(errors)}`);
    this.name = "InvalidMessageError";
  }
}

/** 큐에서 받은 본문을 audit.request v1로 해석한다. JSON이 아니거나 스키마에 맞지 않으면 InvalidMessageError */
export function parseAuditRequest(body: string): AuditRequestV1 {
  let data: unknown;
  try {
    data = JSON.parse(body);
  } catch (e) {
    throw new InvalidMessageError("audit.request", [
      {
        keyword: "json",
        instancePath: "",
        schemaPath: "",
        params: {},
        message: (e as Error).message,
      },
    ]);
  }
  if (!validateRequest(data)) {
    throw new InvalidMessageError("audit.request", validateRequest.errors ?? []);
  }
  return data;
}

/** 발행 전에 결과가 audit.result v1에 맞는지 확인한다 */
export function assertAuditResult(result: AuditResultV1): void {
  if (!validateResult(result)) {
    throw new InvalidMessageError("audit.result", validateResult.errors ?? []);
  }
}
