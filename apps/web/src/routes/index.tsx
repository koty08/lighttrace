import { createFileRoute } from "@tanstack/react-router";

// 측정 요청 화면은 다음 작업(PR 4)에서 만든다. 지금은 상단 바의 입력으로 측정을 요청한다
export const Route = createFileRoute("/")({
  component: HomePage,
});

function HomePage() {
  return (
    <div className="px-4 py-10 sm:px-8">
      <h1 className="text-2xl font-bold">LightTrace</h1>
      <p className="mt-2 text-ink-muted">
        위 입력란에 주소를 넣고 측정하면 성능과 접근성 리포트를 볼 수 있습니다.
      </p>
    </div>
  );
}
