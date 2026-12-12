import { createFileRoute } from "@tanstack/react-router";
import { AuditRequest, requestSearchSchema } from "../features/audit";

export const Route = createFileRoute("/")({
  validateSearch: requestSearchSchema,
  component: RequestPage,
});

function RequestPage() {
  const { url } = Route.useSearch();
  // 로그인하고 돌아와 주소가 바뀌면 입력칸을 새 주소로 다시 그린다
  return <AuditRequest key={url} initialUrl={url} />;
}
