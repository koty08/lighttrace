import { screen, waitFor } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockApi } from "../test/api";
import { ME } from "../test/fixtures";
import { renderRoute } from "../test/render";

const PROVIDERS = [
  { id: "github", name: "GitHub" },
  { id: "google", name: "Google" },
];

function mockProviders(providers = PROVIDERS, options: Parameters<typeof mockApi>[1] = {}) {
  return mockApi(
    (method, path) => (path === "/api/v1/auth/providers" ? providers : undefined),
    options,
  );
}

describe("login page", () => {
  it("offers each configured provider, coming back to where login started", async () => {
    mockProviders();
    renderRoute("/login?redirect=%2Faudits%2Fabc%3Fcategory%3Dperformance");

    expect(await screen.findByRole("heading", { level: 1, name: "로그인" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "GitHub으로 계속하기" })).toHaveAttribute(
      "href",
      "/api/v1/auth/login/github?redirect=%2Faudits%2Fabc%3Fcategory%3Dperformance",
    );
    expect(screen.getByRole("link", { name: "Google로 계속하기" })).toHaveAttribute(
      "href",
      "/api/v1/auth/login/google?redirect=%2Faudits%2Fabc%3Fcategory%3Dperformance",
    );
    // 이 화면에서는 상단 바의 로그인 링크와 측정 요청 입력칸을 띄우지 않는다(누르면 이 화면으로 돌아올 뿐이다)
    expect(screen.queryByRole("link", { name: "로그인" })).not.toBeInTheDocument();
    expect(screen.queryByRole("textbox")).not.toBeInTheDocument();
  });

  it("drops a redirect to another site", async () => {
    mockProviders();
    renderRoute("/login?redirect=%2F%2Fevil.example");

    expect(await screen.findByRole("link", { name: "GitHub으로 계속하기" })).toHaveAttribute(
      "href",
      "/api/v1/auth/login/github",
    );
  });

  it("only offers providers the api has keys for", async () => {
    mockProviders([{ id: "github", name: "GitHub" }]);
    renderRoute("/login");

    await screen.findByRole("link", { name: "GitHub으로 계속하기" });
    expect(screen.queryByRole("link", { name: "Google로 계속하기" })).not.toBeInTheDocument();
  });

  it("says so when no provider is available", async () => {
    mockProviders([]);
    renderRoute("/login");

    expect(await screen.findByText(/지금은 로그인할 수 없습니다/)).toBeInTheDocument();
  });

  it("keeps where to return when login failed, so trying again still comes back", async () => {
    mockProviders();
    renderRoute("/login?error=oauth&redirect=%2Faudits%2Fabc");

    expect(await screen.findByRole("alert")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "GitHub으로 계속하기" })).toHaveAttribute(
      "href",
      "/api/v1/auth/login/github?redirect=%2Faudits%2Fabc",
    );
  });

  it.each([
    ["oauth", "로그인하지 못했습니다. 다시 시도해 주세요."],
    ["unavailable", "이 방법으로는 지금 로그인할 수 없습니다. 다른 방법으로 로그인해 주세요."],
  ])("explains why login came back with error=%s", async (error, message) => {
    mockProviders();
    renderRoute(`/login?error=${error}`);

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
  });

  it("sends someone already logged in straight to where they were going", async () => {
    mockProviders(PROVIDERS, { me: ME });
    const { router } = renderRoute("/login?redirect=%2Faccount");

    await waitFor(() => expect(router.state.location.pathname).toBe("/account"));
  });
});
