import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { mockApi, problem } from "../test/api";
import { ME, pendingAudit } from "../test/fixtures";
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
