import type { ProxyOptions } from "vite";

// 개발 중에는 api(Spring Boot, 8080)로 넘긴다. 배포 환경의 연결 방식은 8단계에서 정한다.
// OAuth 로그인의 인가 시작(/oauth2)과 콜백(/login/oauth2)도 넘겨, 콜백 주소와 세션 쿠키가 web과 같은 출처가 되게 한다.
// web 화면 /login은 넘기지 않는다.
// Host 헤더는 바꾸지 않는다(changeOrigin: false). 문자열로 적으면 changeOrigin: true가 되어 api가 Host를 localhost:8080으로
// 받고, OAuth 콜백 주소(redirect_uri)를 8080으로 만든다 (dev-proxy.test.ts)
export const API_PROXY_PATHS = ["/api", "/oauth2", "/login/oauth2"] as const;

export const devProxy: Record<string, ProxyOptions> = Object.fromEntries(
  API_PROXY_PATHS.map((path) => [path, { target: "http://localhost:8080", changeOrigin: false }]),
);
