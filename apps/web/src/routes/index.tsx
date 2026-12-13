import { createFileRoute } from "@tanstack/react-router";
import { auditHistoryQueryOptions, AuditRequest, requestSearchSchema } from "../features/audit";
import { meQueryOptions } from "../features/auth";

export const Route = createFileRoute("/")({
  validateSearch: requestSearchSchema,
  // 기록을 먼저 받아 예시 장부가 그려졌다가 밀려 내려가지 않게 한다. 받지 못해도 측정 요청은 할 수 있다.
  // 받아 둔 기록이 있으면 기다리지 않고 그것부터 그린 뒤 새로 받는다. 응답이 느려도 화면 이동이 멈추지 않게 한다
  loader: async ({ context: { queryClient } }) => {
    const me = await queryClient.ensureQueryData(meQueryOptions).catch(() => null);
    if (!me) {
      return;
    }
    const loading = queryClient.prefetchQuery(auditHistoryQueryOptions);
    if (queryClient.getQueryData(auditHistoryQueryOptions.queryKey) === undefined) {
      await loading;
    }
  },
  component: RequestPage,
});

function RequestPage() {
  const { url } = Route.useSearch();
  // 로그인하고 돌아와 주소가 바뀌면 입력칸을 새 주소로 다시 그린다
  return <AuditRequest key={url} initialUrl={url} />;
}
