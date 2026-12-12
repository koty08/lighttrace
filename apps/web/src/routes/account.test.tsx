import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { mockApi, problem } from "../test/api";
import { ME } from "../test/fixtures";
import { renderRoute } from "../test/render";

function mockAccount() {
  return mockApi(
    (method, path) => {
      if (method === "POST" && path === "/api/v1/auth/logout") {
        return new Response(null, { status: 204 });
      }
      if (method === "DELETE" && path === "/api/v1/me") {
        return new Response(null, { status: 204 });
      }
      return undefined;
    },
    { me: ME },
  );
}

function requests(fetch: ReturnType<typeof mockApi>) {
  return fetch.mock.calls.map(([input]) => {
    const request = input as Request;
    return `${request.method} ${new URL(request.url).pathname}`;
  });
}

describe("account page", () => {
  it("sends someone not logged in to log in first, coming back here", async () => {
    mockApi(() => undefined);
    const { router } = renderRoute("/account");

    await waitFor(() => expect(router.state.location.pathname).toBe("/login"));
    expect(router.state.location.search).toEqual({ redirect: "/account" });
  });

  it("shows who is logged in and with what", async () => {
    mockAccount();
    renderRoute("/account");

    expect(await screen.findByRole("heading", { level: 1, name: "계정" })).toBeInTheDocument();
    expect(screen.getByText("홍길동", { selector: "dd" })).toBeInTheDocument();
    expect(screen.getByText("GitHub")).toBeInTheDocument();
  });

  it("logs out and goes back to the request page", async () => {
    const fetch = mockAccount();
    const user = userEvent.setup();
    const { router } = renderRoute("/account");

    await user.click(await screen.findByRole("button", { name: "로그아웃" }));

    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
    expect(requests(fetch)).toContain("POST /api/v1/auth/logout");
    expect(screen.getByRole("link", { name: "로그인" })).toBeInTheDocument();
  });

  it("asks once more before deleting the account, starting on cancel", async () => {
    const fetch = mockAccount();
    const user = userEvent.setup();
    renderRoute("/account");

    const trigger = await screen.findByRole("button", { name: "계정 삭제" });
    await user.click(trigger);

    const dialog = screen.getByRole("dialog", { name: "계정을 삭제할까요?" });
    expect(dialog).toHaveAccessibleDescription(/리포트 링크는 그대로 열립니다/);
    expect(within(dialog).getByRole("button", { name: "취소" })).toHaveFocus();

    await user.click(within(dialog).getByRole("button", { name: "취소" }));
    expect(dialog).not.toHaveAttribute("open");
    expect(requests(fetch)).not.toContain("DELETE /api/v1/me");
  });

  it("sends someone whose session ended to log in instead of deleting", async () => {
    mockApi(
      (method, path) =>
        method === "DELETE" && path === "/api/v1/me"
          ? problem(401, "로그인이 필요합니다")
          : undefined,
      { me: ME },
    );
    const user = userEvent.setup();
    const { router } = renderRoute("/account");

    await user.click(await screen.findByRole("button", { name: "계정 삭제" }));
    const dialog = screen.getByRole("dialog", { name: "계정을 삭제할까요?" });
    await user.click(within(dialog).getByRole("button", { name: "계정 삭제" }));

    await waitFor(() => expect(router.state.location.pathname).toBe("/login"));
    expect(router.state.location.search).toEqual({ redirect: "/account" });
    expect(screen.queryByRole("link", { name: "홍길동 계정" })).not.toBeInTheDocument();
  });

  it("deletes the account and goes back to the request page logged out", async () => {
    const fetch = mockAccount();
    const user = userEvent.setup();
    const { router } = renderRoute("/account");

    await user.click(await screen.findByRole("button", { name: "계정 삭제" }));
    const dialog = screen.getByRole("dialog", { name: "계정을 삭제할까요?" });
    await user.click(within(dialog).getByRole("button", { name: "계정 삭제" }));

    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
    expect(requests(fetch)).toContain("DELETE /api/v1/me");
    expect(screen.getByRole("link", { name: "로그인" })).toBeInTheDocument();
  });
});
