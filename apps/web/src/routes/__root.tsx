import { createRootRouteWithContext, Link, Outlet } from "@tanstack/react-router";
import { lazy, Suspense } from "react";
import type { RouterContext } from "../app/router";

// 개발 도구는 개발 서버에서만 불러온다 (테스트·빌드에서는 빠진다)
const Devtools =
  import.meta.env.DEV && import.meta.env.MODE !== "test"
    ? lazy(() => import("../app/Devtools"))
    : () => null;

export const Route = createRootRouteWithContext<RouterContext>()({
  component: RootLayout,
  notFoundComponent: NotFound,
});

function RootLayout() {
  return (
    <>
      <Outlet />
      <Suspense>
        <Devtools />
      </Suspense>
    </>
  );
}

function NotFound() {
  return (
    <main className="p-8">
      <h1 className="text-xl font-bold">페이지를 찾을 수 없습니다</h1>
      <p className="mt-2">
        <Link to="/" className="underline">
          측정 요청으로 돌아가기
        </Link>
      </p>
    </main>
  );
}
