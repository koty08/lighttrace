import { QueryClient } from "@tanstack/react-query";
import { describe, expect, it } from "vitest";
import { AUDIT_ID, historyItem, pendingAudit } from "../../../test/fixtures";
import type { Audit, AuditHistoryItem } from "./queries";
import {
  auditHistoryQueryOptions,
  auditQueryOptions,
  PENDING_POLL_INTERVAL_MS,
  pollInterval,
} from "./queries";

describe("pollInterval", () => {
  it("polls while the audit is pending", () => {
    expect(pollInterval(pendingAudit())).toBe(PENDING_POLL_INTERVAL_MS);
  });

  it.each(["COMPLETED", "FAILED"] as const)("stops polling once the audit is %s", (status) => {
    expect(pollInterval(pendingAudit({ status }))).toBe(false);
  });

  it("does not poll before the first response", () => {
    expect(pollInterval(undefined)).toBe(false);
  });
});

describe("auditQueryOptions", () => {
  // 쿼리에 실제로 연결된 refetchInterval이 pollInterval을 따르는지 본다
  function refetchIntervalFor(audit: Audit) {
    const options = auditQueryOptions(AUDIT_ID);
    const queryClient = new QueryClient();
    queryClient.setQueryData(options.queryKey, audit);
    const query = queryClient.getQueryCache().find({ queryKey: options.queryKey });
    const { refetchInterval } = options;
    if (typeof refetchInterval !== "function" || !query) {
      throw new Error("auditQueryOptions must poll with a refetchInterval function");
    }
    // 캐시에서 꺼낸 Query는 키 타입 정보가 없어 refetchInterval의 인자 타입으로 맞춘다
    return refetchInterval(query as unknown as Parameters<typeof refetchInterval>[0]);
  }

  it("refetches a pending audit every poll interval", () => {
    expect(refetchIntervalFor(pendingAudit())).toBe(PENDING_POLL_INTERVAL_MS);
  });

  it("stops refetching a completed audit", () => {
    expect(refetchIntervalFor(pendingAudit({ status: "COMPLETED" }))).toBe(false);
  });
});

describe("auditHistoryQueryOptions", () => {
  function refetchIntervalFor(audits: AuditHistoryItem[]) {
    const { queryKey, refetchInterval } = auditHistoryQueryOptions;
    const queryClient = new QueryClient();
    queryClient.setQueryData(queryKey, audits);
    const query = queryClient.getQueryCache().find({ queryKey });
    if (typeof refetchInterval !== "function" || !query) {
      throw new Error("auditHistoryQueryOptions must poll with a refetchInterval function");
    }
    return refetchInterval(query as unknown as Parameters<typeof refetchInterval>[0]);
  }

  it("polls while any recent audit is still being measured", () => {
    expect(refetchIntervalFor([historyItem(), historyItem({ status: "PENDING" })])).toBe(
      PENDING_POLL_INTERVAL_MS,
    );
  });

  it("does not poll once every audit has a result", () => {
    expect(refetchIntervalFor([historyItem(), historyItem({ status: "FAILED" })])).toBe(false);
    expect(refetchIntervalFor([])).toBe(false);
  });
});
