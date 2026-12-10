import { createFileRoute } from "@tanstack/react-router";

// 측정 요청 화면은 4단계 화면 작업에서 만든다. 지금은 라우트 자리만 잡는다
export const Route = createFileRoute("/")({
  component: HomePage,
});

function HomePage() {
  return (
    <main className="p-8">
      <h1 className="text-2xl font-bold">LightTrace</h1>
      <p className="mt-2">웹사이트의 성능과 접근성을 측정합니다.</p>
    </main>
  );
}
