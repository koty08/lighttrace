import { readdirSync, readFileSync } from "node:fs";
import { basename, join } from "node:path";
import { Ajv2020 } from "ajv/dist/2020.js";
import addFormatsModule from "ajv-formats";
import { describe, expect, it } from "vitest";

// ajv-formats는 CommonJS라 NodeNext에서는 default import가 module.exports가 된다
const addFormats = addFormatsModule.default;

const root = join(import.meta.dirname, "..");
const messageTypes = ["audit.request", "audit.result"] as const;

function readJson(path: string): unknown {
  return JSON.parse(readFileSync(path, "utf8"));
}

function examples(type: string, kind: "valid" | "invalid"): [string, unknown][] {
  const dir = join(root, "examples", type, kind);
  return readdirSync(dir)
    .filter((file) => file.endsWith(".json"))
    .map((file) => [basename(file, ".json"), readJson(join(dir, file))]);
}

describe.each(messageTypes)("%s v1", (type) => {
  const ajv = new Ajv2020({ strict: true, allErrors: true });
  addFormats(ajv);
  const validate = ajv.compile(readJson(join(root, "schemas", `${type}.v1.schema.json`)) as object);

  const valid = examples(type, "valid");
  const invalid = examples(type, "invalid");

  it("has examples", () => {
    expect(valid.length).toBeGreaterThan(0);
    expect(invalid.length).toBeGreaterThan(0);
  });

  it.each(valid)("accepts %s", (_name, message) => {
    const ok = validate(message);
    expect(validate.errors ?? []).toEqual([]);
    expect(ok).toBe(true);
  });

  it.each(invalid)("rejects %s", (_name, message) => {
    expect(validate(message)).toBe(false);
  });
});
