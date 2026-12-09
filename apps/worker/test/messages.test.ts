import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { InvalidMessageError, parseAuditRequest } from "../src/messages.js";

// packages/schema의 예시로 worker 쪽 검증기가 스키마와 같게 동작하는지 확인한다
const examplesDir = join(import.meta.dirname, "../../../packages/schema/examples/audit.request");

function examples(kind: "valid" | "invalid"): [string, string][] {
  const dir = join(examplesDir, kind);
  return readdirSync(dir)
    .filter((file) => file.endsWith(".json"))
    .map((file) => [file, readFileSync(join(dir, file), "utf8")]);
}

describe("parseAuditRequest", () => {
  it.each(examples("valid"))("accepts %s", (_file, body) => {
    expect(parseAuditRequest(body)).toEqual(JSON.parse(body));
  });

  it.each(examples("invalid"))("rejects %s", (_file, body) => {
    expect(() => parseAuditRequest(body)).toThrow(InvalidMessageError);
  });

  it("rejects a body that is not JSON", () => {
    expect(() => parseAuditRequest("not json")).toThrow(InvalidMessageError);
  });
});
