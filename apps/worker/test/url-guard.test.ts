import { describe, expect, it } from "vitest";
import { AuditFailedError } from "../src/lighthouse/run-audit.js";
import { assertPublicUrl, type Lookup } from "../src/url/url-guard.js";

// api의 PublicUrlPolicyTests와 같은 케이스를 쓴다

/** DNS 대신 쓰는 이름 → 주소 표. 표에 없는 이름은 해석되지 않는다 */
const DNS: Record<string, string[]> = {
  "example.com": ["93.184.215.14"],
  "dual.example.com": ["93.184.215.14", "2606:2800:21f:cb07:6820:80da:af6b:8b2c"],
  "rebind.example.com": ["93.184.215.14", "10.0.0.5"],
  "internal.example.com": ["192.168.0.10"],
  "metadata.example.com": ["169.254.169.254"],
};

const fakeLookup: Lookup = (host) => {
  const addresses = DNS[host];
  return addresses
    ? Promise.resolve(addresses)
    : Promise.reject(new Error(`getaddrinfo ENOTFOUND ${host}`));
};

const check = (url: string, allowedHosts: string[] = []) =>
  assertPublicUrl(url, { allowedHosts, lookup: fakeLookup });

async function failureOf(promise: Promise<void>): Promise<AuditFailedError> {
  const error: unknown = await promise.then(
    () => undefined,
    (e: unknown) => e,
  );
  if (!(error instanceof AuditFailedError)) throw new Error(`expected AuditFailedError: ${error}`);
  return error;
}

describe("assertPublicUrl", () => {
  it.each([
    "https://example.com",
    "http://example.com:8080/path?q=1",
    "HTTPS://EXAMPLE.COM.",
    "https://dual.example.com/",
    "http://93.184.215.14/",
    "http://[2606:2800:21f:cb07:6820:80da:af6b:8b2c]/",
  ])("allows public address %s", async (url) => {
    await expect(check(url)).resolves.toBeUndefined();
  });

  it.each([
    "http://localhost/",
    "http://LOCALHOST.:8080/",
    "http://app.localhost/",
    "http://0.0.0.0/",
    "http://0.1.2.3/",
    "http://127.0.0.1/",
    "http://127.255.255.254/",
    "http://10.1.2.3/",
    "http://172.16.0.1/",
    "http://172.31.255.255/",
    "http://192.168.0.1/",
    "http://169.254.169.254/latest",
    "http://224.0.0.1/",
    "http://[::]/",
    "http://[::1]/",
    "http://[fc00::1]/",
    "http://[fd12:3456::1]/",
    "http://[fe80::1]/",
    "http://[ff02::1]/",
    "http://[::ffff:127.0.0.1]/",
    "http://[::ffff:a9fe:a9fe]/",
    "https://internal.example.com/",
    "https://metadata.example.com/",
    "https://rebind.example.com/",
    // URL 파서가 127.0.0.1로 바꾸는 표기
    "http://0x7f.1/",
    "http://2130706433/",
  ])("blocks local or private address %s without retrying", async (url) => {
    const error = await failureOf(check(url));

    expect(error.code).toBe("BLOCKED_URL");
    expect(error.retryable).toBe(false);
  });

  it.each([
    "http://172.15.255.255/",
    "http://172.32.0.0/",
    "http://192.169.0.1/",
    "http://11.0.0.1/",
    "http://169.255.0.1/",
  ])("allows address just outside blocked ranges %s", async (url) => {
    await expect(check(url)).resolves.toBeUndefined();
  });

  it.each(["ftp://example.com/", "file:///etc/passwd", "javascript:alert(1)", "example.com"])(
    "blocks non-http URL %s",
    async (url) => {
      expect((await failureOf(check(url))).code).toBe("BLOCKED_URL");
    },
  );

  it("reports an unresolvable host as a retryable DNS_FAILURE", async () => {
    const error = await failureOf(check("https://no-such-host.example/"));

    expect(error.code).toBe("DNS_FAILURE");
    expect(error.retryable).toBe(true);
  });

  it("skips the check for allowed hosts", async () => {
    await expect(check("http://target-site/", ["target-site"])).resolves.toBeUndefined();
    await expect(check("http://TARGET-SITE./page", ["target-site"])).resolves.toBeUndefined();
    expect((await failureOf(check("http://other-site/", ["target-site"]))).code).toBe(
      "DNS_FAILURE",
    );
  });
});
