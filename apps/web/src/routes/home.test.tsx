import { act, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { mockApi, problem } from "../test/api";
import type { AuditHistoryItem } from "../features/audit";
import { auditHistoryQueryOptions, PENDING_POLL_INTERVAL_MS } from "../features/audit";
import type { Me } from "../features/auth";
import { authKeys } from "../features/auth";
import { historyItem, ME, pendingAudit } from "../test/fixtures";
import { renderRoute } from "../test/render";

const NEW_ID = "01JF3K9Q0000000000000000NEW";

describe("audit request page", () => {
  it("has one address field, without the top bar copy of it", async () => {
    renderRoute("/");

    await screen.findByRole("heading", { level: 1, name: "측정할 주소" });
    expect(screen.getAllByRole("textbox")).toHaveLength(1);
    expect(screen.getByRole("textbox", { name: "측정할 주소" })).toHaveAttribute(
      "placeholder",
      "https://example.com",
    );
    expect(screen.getByText(/성능은 3회 중 가운데 실행을 씁니다/)).toBeInTheDocument();
  });

  it("shows how to read a report with a real ledger from 100.0 down to its score", async () => {
    renderRoute("/");

    const ledger = await screen.findByRole("table", { name: /예시 리포트의 접근성 감점 내역/ });
    const balances = within(ledger)
      .getAllByRole("row")
      .slice(1)
      .map((row) => within(row).getAllByRole("cell").at(-1)?.textContent);
    // 감점 5건이 잔액을 한 줄씩 깎아 실제 점수 85.0에 닿는다
    expect(balances).toEqual(["100.0", "95.5", "91.0", "87.8", "86.4", "85.0", "85.0"]);
    expect(screen.getByText("예시")).toBeInTheDocument();
    expect(screen.getByText(/www\.naver\.com 접근성/)).toBeInTheDocument();
  });

  it("requests an audit and opens its report, where the top bar field comes back", async () => {
    const fetch = mockApi(
      (method, path) => {
        if (method === "POST" && path === "/api/v1/audits") {
          return Response.json(pendingAudit({ id: NEW_ID }), { status: 202 });
        }
        if (method === "GET" && path === `/api/v1/audits/${NEW_ID}`) {
          return pendingAudit({ id: NEW_ID });
        }
        return undefined;
      },
      { me: ME },
    );
    const user = userEvent.setup();
    const { router } = renderRoute("/");

    await user.type(await screen.findByRole("textbox", { name: "측정할 주소" }), "example.com");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    await waitFor(() => expect(router.state.location.pathname).toBe(`/audits/${NEW_ID}`));
    const post = fetch.mock.calls
      .map(([input]) => input as Request)
      .find((request) => request.method === "POST");
    expect(await post?.json()).toEqual({ url: "https://example.com" });
    expect(await screen.findByRole("textbox", { name: "측정할 주소" })).toHaveAttribute(
      "placeholder",
      "측정할 주소 (https://…)",
    );
  });

  it("puts an invalid address error right under the field", async () => {
    const user = userEvent.setup();
    renderRoute("/");

    const input = await screen.findByRole("textbox", { name: "측정할 주소" });
    await user.type(input, "ftp://example.com");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("http 또는 https로 시작하는 웹 주소를 입력하세요");
    expect(input).toHaveAttribute("aria-invalid", "true");
    expect(input).toHaveAccessibleDescription("http 또는 https로 시작하는 웹 주소를 입력하세요");
  });

  it("says when the address has a space in it", async () => {
    const fetch = mockApi(() => undefined);
    const user = userEvent.setup();
    renderRoute("/");

    await user.type(await screen.findByRole("textbox", { name: "측정할 주소" }), "exa mple.com");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("주소에 공백이 들어 있습니다");
    expect(fetch.mock.calls.map(([input]) => (input as Request).method)).not.toContain("POST");
  });

  it("shows why the server refused the address", async () => {
    mockApi(
      (method) =>
        method === "POST"
          ? problem(400, "요청 값이 올바르지 않습니다", {
              errors: { url: "사설 IP 대역으로 연결되는 주소는 측정할 수 없습니다" },
            })
          : undefined,
      { me: ME },
    );
    const user = userEvent.setup();
    const { router } = renderRoute("/");

    await user.type(
      await screen.findByRole("textbox", { name: "측정할 주소" }),
      "http://192.168.0.1",
    );
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "사설 IP 대역으로 연결되는 주소는 측정할 수 없습니다",
    );
    expect(router.state.location.pathname).toBe("/");
  });

  it("tells a visitor that measuring needs a login, and sends them to log in keeping the address", async () => {
    const fetch = mockApi(() => undefined);
    const user = userEvent.setup();
    const { router } = renderRoute("/");

    expect(await screen.findByText(/측정하려면 로그인이 필요합니다/)).toBeInTheDocument();
    await user.type(screen.getByRole("textbox", { name: "측정할 주소" }), "example.com");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    await waitFor(() => expect(router.state.location.pathname).toBe("/login"));
    expect(router.state.location.search).toEqual({
      redirect: `/?url=${encodeURIComponent("https://example.com")}`,
    });
    expect(fetch.mock.calls.map(([input]) => (input as Request).method)).not.toContain("POST");
  });

  it("sends someone whose session ended to log in, keeping the address", async () => {
    mockApi((method) => (method === "POST" ? problem(401, "로그인이 필요합니다") : undefined), {
      me: ME,
    });
    const user = userEvent.setup();
    const { router } = renderRoute("/");

    await user.type(await screen.findByRole("textbox", { name: "측정할 주소" }), "example.com");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    await waitFor(() => expect(router.state.location.pathname).toBe("/login"));
    expect(router.state.location.search).toEqual({
      redirect: `/?url=${encodeURIComponent("https://example.com")}`,
    });
    // 로그인 화면으로 넘어가기 전에 입력칸에 오류를 붙이지 않는다
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    // 로그인 화면이므로 상단 바의 내 이름도 사라진다
    expect(screen.queryByRole("link", { name: "홍길동 계정" })).not.toBeInTheDocument();
  });

  it("fills in the address a visitor typed before logging in", async () => {
    mockApi(() => undefined, { me: ME });
    renderRoute(`/?url=${encodeURIComponent("https://example.com")}`);

    expect(await screen.findByRole("textbox", { name: "측정할 주소" })).toHaveValue(
      "https://example.com",
    );
    expect(screen.queryByText(/측정하려면 로그인이 필요합니다/)).not.toBeInTheDocument();
  });
});

describe("recent audits", () => {
  const NAVER = historyItem();
  const GITHUB = historyItem({ id: NEW_ID, url: "https://github.com" });

  /** 지우기까지 되는 서버 흉내. remove를 주면 DELETE 응답을 바꾼다 */
  function mockHistory(initial: AuditHistoryItem[], remove?: () => Response) {
    let audits = initial;
    return mockApi(
      (method, path) => {
        if (path === "/api/v1/me/audits") {
          return audits;
        }
        if (method === "DELETE") {
          if (remove) {
            return remove();
          }
          audits = audits.filter((audit) => !path.endsWith(audit.id));
          return new Response(null, { status: 204 });
        }
        return undefined;
      },
      { me: ME },
    );
  }

  it("puts my recent audits above the example, which folds to its heading", async () => {
    mockHistory([NAVER, GITHUB]);
    const user = userEvent.setup();
    renderRoute("/");

    expect(await screen.findByRole("heading", { name: "최근 측정 2건" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "github.com" })).toHaveAttribute(
      "href",
      `/audits/${NEW_ID}`,
    );
    expect(screen.getByText(/지우기는 이 목록에서만 빼며/)).toBeInTheDocument();
    const example = screen.getByRole("button", { name: "리포트는 통장처럼 읽습니다" });
    expect(example).toHaveAttribute("aria-expanded", "false");
    expect(screen.queryByRole("table", { name: /예시 리포트/ })).not.toBeInTheDocument();

    await user.click(example);
    expect(example).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByRole("table", { name: /예시 리포트/ })).toBeInTheDocument();
  });

  it("keeps the example open for someone who has not measured anything yet", async () => {
    mockHistory([]);
    renderRoute("/");

    expect(await screen.findByText(/^기록에 남은 측정이 없습니다/)).toBeInTheDocument();
    expect(screen.getByRole("table", { name: /예시 리포트/ })).toBeInTheDocument();
  });

  it("does not ask for the history of a visitor who is not logged in", async () => {
    const fetch = mockApi(() => undefined);
    renderRoute("/");

    await screen.findByRole("table", { name: /예시 리포트/ });
    expect(screen.queryByRole("heading", { name: /최근 측정/ })).not.toBeInTheDocument();
    expect(fetch.mock.calls.map(([input]) => (input as Request).url)).not.toContainEqual(
      expect.stringContaining("/me/audits"),
    );
  });

  it("removes an audit from the list and moves focus to the next one", async () => {
    const fetch = mockHistory([NAVER, GITHUB]);
    const user = userEvent.setup();
    renderRoute("/");

    await user.click(
      await screen.findByRole("button", { name: /^www\.naver\.com .* 측정 기록 지우기$/ }),
    );

    expect(await screen.findByRole("heading", { name: "최근 측정 1건" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "github.com" })).toHaveFocus();
    const removed = fetch.mock.calls
      .map(([input]) => input as Request)
      .filter((request) => request.method === "DELETE");
    expect(removed.map((request) => new URL(request.url).pathname)).toEqual([
      `/api/v1/me/audits/${NAVER.id}`,
    ]);
  });

  it("keeps the row and says so when removing fails", async () => {
    mockHistory([NAVER], () => problem(500, "잠시 뒤 다시 시도해 주세요"));
    const user = userEvent.setup();
    renderRoute("/");

    await user.click(await screen.findByRole("button", { name: /측정 기록 지우기$/ }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "www.naver.com 기록을 지우지 못했습니다. 잠시 뒤 다시 시도해 주세요",
    );
    expect(screen.getByRole("link", { name: "www.naver.com" })).toBeInTheDocument();
  });

  it("reports a failed removal even when another removal finishes after it", async () => {
    let failFirst: (response: Response) => void = () => {};
    let audits = [NAVER, GITHUB];
    mockApi(
      (method, path) => {
        if (path === "/api/v1/me/audits") {
          return audits;
        }
        if (method === "DELETE" && path.endsWith(NAVER.id)) {
          return new Promise<Response>((resolve) => (failFirst = resolve));
        }
        if (method === "DELETE") {
          audits = audits.filter((audit) => !path.endsWith(audit.id));
          return new Response(null, { status: 204 });
        }
        return undefined;
      },
      { me: ME },
    );
    const user = userEvent.setup();
    renderRoute("/");

    await user.click(await screen.findByRole("button", { name: /^www\.naver\.com .* 지우기$/ }));
    await user.click(screen.getByRole("button", { name: /^github\.com .* 지우기$/ }));
    await waitFor(() =>
      expect(screen.queryByRole("link", { name: "github.com" })).not.toBeInTheDocument(),
    );
    failFirst(problem(500, "잠시 뒤 다시 시도해 주세요"));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "www.naver.com 기록을 지우지 못했습니다",
    );
    expect(screen.getByRole("link", { name: "www.naver.com" })).toBeInTheDocument();
  });

  it("does not bring back a removed row from a list that was on its way", async () => {
    let audits = [NAVER, GITHUB];
    let answerStale: () => void = () => {};
    let holdNext = false;
    mockApi(
      (method, path) => {
        if (path === "/api/v1/me/audits") {
          if (holdNext) {
            holdNext = false;
            const stale = audits;
            return new Promise((resolve) => (answerStale = () => resolve(stale)));
          }
          return audits;
        }
        if (method === "DELETE") {
          audits = audits.filter((audit) => !path.endsWith(audit.id));
          return new Response(null, { status: 204 });
        }
        return undefined;
      },
      { me: ME },
    );
    const user = userEvent.setup();
    const { queryClient } = renderRoute("/");
    const remove = await screen.findByRole("button", { name: /^www\.naver\.com .* 지우기$/ });

    // 지우기 전에 보낸 조회(폴링 등)가 지우기보다 늦게 온다
    holdNext = true;
    void queryClient.refetchQueries({ queryKey: auditHistoryQueryOptions.queryKey });
    await user.click(remove);
    expect(await screen.findByRole("heading", { name: "최근 측정 1건" })).toBeInTheDocument();
    // 늦은 응답이 도착해 처리될 때까지 기다린다
    await act(async () => {
      answerStale();
      await new Promise((resolve) => setTimeout(resolve, 50));
    });

    expect(screen.getByRole("heading", { name: "최근 측정 1건" })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "www.naver.com" })).not.toBeInTheDocument();
  });

  it("shows an audit I just requested when I come back to the page", async () => {
    let audits = [NAVER];
    mockApi(
      (method, path) => {
        if (path === "/api/v1/me/audits") {
          return audits;
        }
        if (method === "POST" && path === "/api/v1/audits") {
          audits = [
            historyItem({ id: NEW_ID, url: "https://example.com/", status: "PENDING" }),
            ...audits,
          ];
          return Response.json(pendingAudit({ id: NEW_ID }), { status: 202 });
        }
        if (method === "GET" && path === `/api/v1/audits/${NEW_ID}`) {
          return pendingAudit({ id: NEW_ID });
        }
        return undefined;
      },
      { me: ME },
    );
    const user = userEvent.setup();
    const { router } = renderRoute("/");

    await screen.findByRole("heading", { name: "최근 측정 1건" });
    await user.type(screen.getByRole("textbox", { name: "측정할 주소" }), "example.com");
    await user.click(screen.getByRole("button", { name: "측정하기" }));
    await waitFor(() => expect(router.state.location.pathname).toBe(`/audits/${NEW_ID}`));
    await act(() => router.navigate({ to: "/" }));

    expect(await screen.findByRole("heading", { name: "최근 측정 2건" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "example.com" })).toHaveAttribute(
      "href",
      `/audits/${NEW_ID}`,
    );
  });

  it("polls while an audit is being measured and goes back to the logged-out page when the session ends", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      let sessionEnded = false;
      mockApi(
        (_method, path) =>
          path === "/api/v1/me/audits"
            ? sessionEnded
              ? problem(401, "로그인이 필요합니다")
              : [historyItem({ status: "PENDING" })]
            : undefined,
        { me: ME },
      );
      renderRoute("/");
      expect(await screen.findByText("측정 중")).toBeInTheDocument();

      sessionEnded = true;
      await act(() => vi.advanceTimersByTimeAsync(PENDING_POLL_INTERVAL_MS));

      expect(await screen.findByText(/측정하려면 로그인이 필요합니다/)).toBeInTheDocument();
      expect(screen.queryByRole("heading", { name: /최근 측정/ })).not.toBeInTheDocument();
    } finally {
      vi.useRealTimers();
    }
  });

  it("does not show the previous person's history after the logged-in account changes", async () => {
    let up = true;
    mockApi(
      (_method, path) =>
        path === "/api/v1/me/audits" ? (up ? [NAVER] : problem(503, "점검 중")) : undefined,
      { me: ME },
    );
    const { queryClient } = renderRoute("/");
    await screen.findByRole("link", { name: "www.naver.com" });

    // 다른 탭에서 다른 계정으로 로그인한 뒤 이 탭이 내 정보를 다시 받았다. 그 사람의 기록은 받지 못했다
    up = false;
    const other: Me = { name: "김철수", provider: "google", providerName: "Google" };
    act(() => queryClient.setQueryData(authKeys.me(), other));

    expect(await screen.findByText(/기록을 불러오지 못했습니다/)).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "www.naver.com" })).not.toBeInTheDocument();
  });

  it("sends someone whose session ended to log in when removing", async () => {
    mockHistory([NAVER], () => problem(401, "로그인이 필요합니다"));
    const user = userEvent.setup();
    const { router } = renderRoute("/");

    await user.click(await screen.findByRole("button", { name: /측정 기록 지우기$/ }));

    await waitFor(() => expect(router.state.location.pathname).toBe("/login"));
    expect(router.state.location.search).toEqual({ redirect: "/" });
  });

  it("still lets me measure when the history cannot be loaded, and loads it again", async () => {
    let up = false;
    mockApi(
      (_method, path) =>
        path === "/api/v1/me/audits" ? (up ? [NAVER] : problem(503, "점검 중")) : undefined,
      { me: ME },
    );
    const user = userEvent.setup();
    renderRoute("/");

    expect(await screen.findByText(/기록을 불러오지 못했습니다/)).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "측정할 주소" })).toBeInTheDocument();
    expect(screen.getByRole("table", { name: /예시 리포트/ })).toBeInTheDocument();

    up = true;
    await user.click(screen.getByRole("button", { name: "다시 불러오기" }));
    // 누른 버튼이 사라지므로 포커스는 제목으로 간다
    expect(await screen.findByRole("heading", { name: "최근 측정 1건" })).toHaveFocus();
  });

  it("goes back to the logged-out page when the session has ended", async () => {
    mockApi(
      (_method, path) =>
        path === "/api/v1/me/audits" ? problem(401, "로그인이 필요합니다") : undefined,
      { me: ME },
    );
    renderRoute("/");

    expect(await screen.findByText(/측정하려면 로그인이 필요합니다/)).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: /최근 측정/ })).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "로그인" })).toBeInTheDocument();
  });
});

describe("top bar account link", () => {
  it("offers to log in, coming back to the current page", async () => {
    mockApi(() => undefined);
    renderRoute("/");

    expect(await screen.findByRole("link", { name: "로그인" })).toHaveAttribute(
      "href",
      "/login?redirect=%2F",
    );
  });

  it("shows the logged-in name, leading to the account page", async () => {
    mockApi(() => undefined, { me: ME });
    renderRoute("/");

    expect(await screen.findByRole("link", { name: "홍길동 계정" })).toHaveAttribute(
      "href",
      "/account",
    );
    expect(screen.queryByRole("link", { name: "로그인" })).not.toBeInTheDocument();
  });
});
