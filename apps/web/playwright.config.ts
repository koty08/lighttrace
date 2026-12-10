import { defineConfig, devices } from "@playwright/test";

const port = 4173;

// E2E는 api 없이 돈다. 각 테스트가 page.route로 /api 응답을 고정 데이터로 바꾼다 (e2e/fixtures.ts)
export default defineConfig({
  testDir: "./e2e",
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? "github" : "list",
  use: {
    baseURL: `http://localhost:${port}`,
    locale: "ko-KR",
    timezoneId: "Asia/Seoul",
    trace: "retain-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  // 배포될 결과물과 같은 프로덕션 빌드를 띄운다 (개발 도구가 빠지고, 라우트 코드 분할이 적용된다)
  webServer: {
    command: `pnpm exec vite build && pnpm exec vite preview --port ${port} --strictPort`,
    url: `http://localhost:${port}`,
    reuseExistingServer: !process.env.CI,
  },
});
