import tailwindcss from "@tailwindcss/vite";
import { tanstackRouter } from "@tanstack/router-plugin/vite";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vitest/config";
import { devProxy } from "./dev-proxy.ts";

export default defineConfig({
  plugins: [
    // 라우터 플러그인은 react 플러그인보다 먼저 둔다 (src/routes → src/routeTree.gen.ts, 라우트 단위 코드 분할)
    tanstackRouter({
      target: "react",
      autoCodeSplitting: true,
      // 라우트 옆에 둔 테스트 파일은 라우트가 아니다
      routeFileIgnorePattern: "\\.test\\.tsx?$",
    }),
    react(),
    tailwindcss(),
  ],
  server: {
    // /api, /oauth2, /login/oauth2를 Host를 바꾸지 않고 8080의 api로 넘긴다 (dev-proxy.ts)
    proxy: devProxy,
  },
  test: {
    environment: "jsdom",
    setupFiles: ["./src/test/setup.ts"],
    include: ["src/**/*.test.{ts,tsx}", "dev-proxy.test.ts"],
    // 날짜 표시는 브라우저 시간대를 따른다. 테스트는 E2E(playwright.config.ts)와 같은 시간대로 고정한다
    env: { TZ: "Asia/Seoul" },
  },
});
