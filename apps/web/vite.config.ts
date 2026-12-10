import tailwindcss from "@tailwindcss/vite";
import { tanstackRouter } from "@tanstack/router-plugin/vite";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vitest/config";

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
    // 개발 중에는 api(Spring Boot, 8080)로 넘긴다. 배포 환경의 연결 방식은 7단계에서 정한다
    proxy: { "/api": "http://localhost:8080" },
  },
  test: {
    environment: "jsdom",
    setupFiles: ["./src/test/setup.ts"],
    include: ["src/**/*.test.{ts,tsx}"],
  },
});
