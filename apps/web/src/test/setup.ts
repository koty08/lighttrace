import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";
import { afterEach, vi } from "vitest";
import { restoreApiMocks } from "./api";

// jsdom은 scrollTo를 구현하지 않는다 (라우터의 스크롤 복원이 부른다). 테스트 파일 전체에 걸쳐 둔다
vi.spyOn(window, "scrollTo").mockImplementation(() => {});
// scrollIntoView도 없다 (장부의 J/K 이동이 부른다)
Element.prototype.scrollIntoView = () => {};
// dialog의 showModal·close도 없다 (계정 삭제 확인). 열림 상태(open)와 close 이벤트만 흉내 낸다
HTMLDialogElement.prototype.showModal = function showModal(this: HTMLDialogElement) {
  this.open = true;
};
HTMLDialogElement.prototype.close = function close(this: HTMLDialogElement) {
  this.open = false;
  this.dispatchEvent(new Event("close"));
};

afterEach(() => {
  cleanup();
  restoreApiMocks();
});
