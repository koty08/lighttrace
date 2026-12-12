import { createRootRouteWithContext, Link, Outlet, useRouterState } from "@tanstack/react-router";
import { lazy, Suspense } from "react";
import type { RouterContext } from "../app/router";
import { AuditUrlForm } from "../features/audit";
import { AccountLink, meQueryOptions } from "../features/auth";

// 개발 도구는 개발 서버에서만 불러온다 (테스트·빌드에서는 빠진다)
const Devtools =
  import.meta.env.DEV && import.meta.env.MODE !== "test"
    ? lazy(() => import("../app/Devtools"))
    : () => null;

export const Route = createRootRouteWithContext<RouterContext>()({
  // 로그인 상태를 먼저 알아 둬 처음부터 로그인 여부에 맞게 그린다. 받지 못하면 로그인하지 않은 것으로 그린다
  loader: ({ context: { queryClient } }) => queryClient.prefetchQuery(meQueryOptions),
  component: RootLayout,
  notFoundComponent: NotFound,
});

function RootLayout() {
  return (
    <>
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-20 focus:rounded-[4px] focus:bg-paper focus:px-3 focus:py-2 focus:text-sm focus:font-semibold"
      >
        본문으로 건너뛰기
      </a>
      <AppBar />
      <main id="main" tabIndex={-1} className="outline-none">
        <Outlet />
      </main>
      <Suspense>
        <Devtools />
      </Suspense>
    </>
  );
}

/**
 * 짙은 청록 상단 바: 로고, 내비(있는 기능만), 측정 요청, 계정 링크. 측정 요청 화면은 본문에 큰 입력칸이 있어 바의 입력칸을 뺀다.
 * 좁은 화면에서는 계정 링크가 로고 줄 오른쪽에 남고 입력칸이 다음 줄로 내려간다
 */
function AppBar() {
  // 이동이 끝난 화면(resolvedLocation) 기준. location은 이동을 시작할 때 바뀌어, 새 화면 청크를 받는 동안 입력칸이 둘이거나 없어 보인다
  const pathname = useRouterState({
    select: (state) => (state.resolvedLocation ?? state.location).pathname,
  });
  // 로그인 화면에서 측정을 요청하면 같은 로그인 화면으로 돌아올 뿐이라 입력칸을 두지 않는다
  const showsUrlForm = pathname !== "/" && pathname !== "/login";
  return (
    <header className="bg-bar text-bar-ink">
      <div className="flex min-h-14 flex-wrap items-center gap-x-10 gap-y-2.5 px-4 py-2.5 sm:flex-nowrap sm:px-8 sm:py-0">
        <Link
          to="/"
          className="flex items-center gap-2 text-lg font-extrabold tracking-[-0.01em] focus-visible:outline-bar-ink"
        >
          <svg aria-hidden="true" viewBox="0 0 32 32" className="size-6">
            <rect width="32" height="32" rx="6" fill="var(--color-bar-deep)" />
            <path
              d="M6 9h7v5h6v5h7"
              fill="none"
              stroke="currentColor"
              strokeWidth="3"
              strokeLinecap="round"
              strokeLinejoin="round"
            />
          </svg>
          LightTrace
        </Link>
        <nav aria-label="주요 메뉴" className="self-stretch">
          <ul className="flex h-full">
            <li className="flex">
              <Link
                to="/"
                activeOptions={{ exact: true }}
                className="flex items-center border-b-2 border-bar-ink text-sm text-bar-ink focus-visible:outline-bar-ink"
              >
                측정
              </Link>
            </li>
          </ul>
        </nav>
        <div className={`ml-auto sm:order-last ${showsUrlForm ? "sm:ml-0" : ""}`}>
          <AccountLink />
        </div>
        {showsUrlForm && (
          <div className="w-full sm:ml-auto sm:w-auto">
            <AuditUrlForm />
          </div>
        )}
      </div>
    </header>
  );
}

function NotFound() {
  return (
    <div className="px-4 py-10 sm:px-8">
      <h1 className="text-2xl font-bold">페이지를 찾을 수 없습니다</h1>
      <p className="mt-4">
        <Link to="/" className="underline hover:no-underline">
          측정 요청으로 돌아가기
        </Link>
      </p>
    </div>
  );
}
