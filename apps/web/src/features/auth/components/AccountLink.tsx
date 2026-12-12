import { Link, useRouterState } from "@tanstack/react-router";
import { useMe } from "../api/queries";

const BAR_LINK =
  "flex shrink-0 items-center text-sm text-bar-ink underline-offset-4 hover:underline focus-visible:outline-bar-ink";

/**
 * 상단 바 오른쪽 끝의 계정 링크. 로그인하지 않았으면 지금 화면으로 돌아오는 "로그인", 로그인했으면 내 이름(계정 화면).
 * 로그아웃과 계정 삭제는 계정 화면에서 한다
 */
export function AccountLink() {
  const me = useMe();
  // 이동이 끝난 화면 기준 (상단 바의 측정 요청 입력과 같다)
  const location = useRouterState({ select: (state) => state.resolvedLocation ?? state.location });

  if (me) {
    return (
      <Link to="/account" className={BAR_LINK}>
        {/* 좁은 화면에서도 로고 줄에 남도록 줄인다 */}
        <span className="max-w-[7rem] truncate sm:max-w-[12rem]">{me.name}</span>{" "}
        <span className="sr-only">계정</span>
      </Link>
    );
  }
  if (location.pathname === "/login") {
    return null;
  }
  return (
    <Link to="/login" search={{ redirect: location.href }} className={BAR_LINK}>
      로그인
    </Link>
  );
}
