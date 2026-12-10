import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";
import { afterEach, vi } from "vitest";
import { restoreApiMocks } from "./api";

// jsdom은 scrollTo를 구현하지 않는다 (라우터의 스크롤 복원이 부른다). 테스트 파일 전체에 걸쳐 둔다
vi.spyOn(window, "scrollTo").mockImplementation(() => {});
// scrollIntoView도 없다 (장부의 J/K 이동이 부른다)
Element.prototype.scrollIntoView = () => {};

afterEach(() => {
  cleanup();
  restoreApiMocks();
});
