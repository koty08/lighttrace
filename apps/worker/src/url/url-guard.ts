// 측정할 URL이 서버가 열어도 되는 공개 주소인지 검사한다 (SSRF 방어, docs/architecture.md 6절).
// api도 저장 전에 같은 기준으로 검사한다 (apps/api/.../common/url/PublicUrlPolicy.java).
//
// 호스트가 해석되는 주소 중 하나라도 아래 대역이면 막는다. IPv4-mapped IPv6(::ffff:a.b.c.d)는 BlockList가 IPv4 규칙으로
// 검사하고, 0x7f.1·2130706433 같은 표기는 URL 파서가 127.0.0.1로 바꿔 준다.
import { lookup } from "node:dns/promises";
import { BlockList, isIP } from "node:net";
import { AuditFailedError } from "../lighthouse/run-audit.js";

const blocked = new BlockList();
blocked.addSubnet("0.0.0.0", 8, "ipv4");
blocked.addSubnet("127.0.0.0", 8, "ipv4");
blocked.addSubnet("10.0.0.0", 8, "ipv4");
blocked.addSubnet("172.16.0.0", 12, "ipv4");
blocked.addSubnet("192.168.0.0", 16, "ipv4");
blocked.addSubnet("169.254.0.0", 16, "ipv4"); // 링크 로컬, 클라우드 메타데이터(169.254.169.254)
blocked.addSubnet("224.0.0.0", 4, "ipv4"); // 멀티캐스트
blocked.addAddress("::", "ipv6");
blocked.addAddress("::1", "ipv6");
blocked.addSubnet("fc00::", 7, "ipv6"); // unique local
blocked.addSubnet("fe80::", 10, "ipv6"); // 링크 로컬
blocked.addSubnet("ff00::", 8, "ipv6"); // 멀티캐스트

/** 호스트 이름을 IP 주소 목록으로 바꾼다. 해석할 수 없으면 던진다 */
export type Lookup = (host: string) => Promise<string[]>;

export const systemLookup: Lookup = async (host) =>
  (await lookup(host, { all: true, verbatim: true })).map((a) => a.address);

export interface UrlGuardOptions {
  /** 검사를 건너뛰는 호스트 이름(소문자). 테스트에서 사설망 측정 대상을 허용할 때만 쓴다 */
  allowedHosts: readonly string[];
  lookup?: Lookup;
}

function blockedUrl(url: string): AuditFailedError {
  return new AuditFailedError(
    "BLOCKED_URL",
    `내부망이나 로컬 주소로 연결되는 주소는 측정할 수 없습니다: ${url}`,
    false,
  );
}

export function isBlockedAddress(address: string): boolean {
  const family = isIP(address);
  if (family === 0) return true; // 주소가 아니면 열지 않는다
  return blocked.check(address, family === 4 ? "ipv4" : "ipv6");
}

/** 막아야 하는 주소면 BLOCKED_URL(재시도 안 함), 해석이 안 되면 DNS_FAILURE(재시도)로 던진다 */
export async function assertPublicUrl(url: string, options: UrlGuardOptions): Promise<void> {
  let parsed: URL;
  try {
    parsed = new URL(url);
  } catch {
    throw blockedUrl(url);
  }
  if (parsed.protocol !== "http:" && parsed.protocol !== "https:") throw blockedUrl(url);

  // URL은 호스트를 소문자로 바꿔 준다. IPv6 괄호와 FQDN 끝의 점은 뗀다
  const host = parsed.hostname.replace(/^\[(.*)\]$/, "$1").replace(/\.$/, "");
  if (options.allowedHosts.includes(host)) return;
  if (host === "localhost" || host.endsWith(".localhost")) throw blockedUrl(url);

  let addresses: string[];
  if (isIP(host)) {
    addresses = [host];
  } else {
    try {
      addresses = await (options.lookup ?? systemLookup)(host);
    } catch (e) {
      throw new AuditFailedError(
        "DNS_FAILURE",
        `주소를 찾을 수 없습니다: ${host} (${(e as Error).message})`,
      );
    }
    if (addresses.length === 0) {
      throw new AuditFailedError("DNS_FAILURE", `주소를 찾을 수 없습니다: ${host}`);
    }
  }
  if (addresses.some(isBlockedAddress)) throw blockedUrl(url);
}
