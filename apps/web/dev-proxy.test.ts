import { describe, expect, it } from "vitest";
import { devProxy } from "./dev-proxy.ts";

describe("dev proxy", () => {
  it("forwards OAuth start and callback to the api", () => {
    expect(Object.keys(devProxy)).toEqual(
      expect.arrayContaining(["/api", "/oauth2", "/login/oauth2"]),
    );
  });

  // Host가 localhost:8080으로 바뀌면 api가 OAuth 콜백 주소를 8080으로 만들어 공급자가 거부한다
  it("keeps the browser's Host so the OAuth callback stays on the web origin", () => {
    for (const options of Object.values(devProxy)) {
      expect(options).toMatchObject({
        target: "http://localhost:8080",
        changeOrigin: false,
      });
    }
  });
});
