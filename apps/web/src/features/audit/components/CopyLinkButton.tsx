import { useEffect, useState } from "react";

type CopyState = "idle" | "copied" | "failed";

/** 지금 화면의 주소(탭과 펼친 행 포함)를 복사한다 */
export function CopyLinkButton() {
  const [state, setState] = useState<CopyState>("idle");

  useEffect(() => {
    if (state === "idle") {
      return;
    }
    const timer = window.setTimeout(() => setState("idle"), 2500);
    return () => window.clearTimeout(timer);
  }, [state]);

  async function copy() {
    try {
      await navigator.clipboard.writeText(window.location.href);
      setState("copied");
    } catch {
      setState("failed");
    }
  }

  return (
    <div className="relative flex shrink-0 items-center gap-3">
      <p
        role="status"
        className="text-[13px] text-ink-muted max-sm:absolute max-sm:top-full max-sm:right-0 max-sm:mt-1 max-sm:w-max max-sm:max-w-[60vw] max-sm:text-right"
      >
        {state === "copied" && "링크를 복사했습니다"}
        {state === "failed" && "복사하지 못했습니다. 주소창의 링크를 복사하세요"}
      </p>
      <button
        type="button"
        onClick={() => void copy()}
        className="h-[34px] shrink-0 rounded-[4px] border border-ink px-3 text-sm text-ink hover:bg-ink hover:text-paper sm:px-3.5"
      >
        <span className="max-sm:sr-only">리포트 </span>링크 복사
      </button>
    </div>
  );
}
