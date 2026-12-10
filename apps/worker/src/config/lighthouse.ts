// Lighthouse·Chrome 실행 설정. 점수 추이를 비교할 수 있도록 측정 설정은 여기 한 곳에서만 정한다.
// throttling은 Lighthouse 기본값을 그대로 쓴다.
import type { Flags } from "lighthouse";

/** chrome-launcher에 넘기는 Chrome 플래그. 컨테이너 안에서도 뜰 수 있게 sandbox와 /dev/shm 사용을 끈다 */
export const chromeFlags = [
  "--headless=new",
  "--no-sandbox",
  "--disable-dev-shm-usage",
  "--disable-gpu",
];

/** 측정마다 공통으로 쓰는 Lighthouse 플래그. port와 onlyCategories는 측정할 때 채운다 */
export const baseLighthouseFlags: Flags = {
  output: "json",
  logLevel: "error",
  // audit 제목·설명·displayValue를 한국어로 받는다. 점수에는 영향이 없다 (docs/architecture.md 4.10)
  locale: "ko",
  // 전체 페이지 스크린샷(base64)은 크기만 크고 저장하지 않으므로 만들지 않는다
  disableFullPageScreenshot: true,
};
