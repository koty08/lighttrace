import { useSuspenseQuery } from "@tanstack/react-query";
import { createFileRoute } from "@tanstack/react-router";
import type { ErrorComponentProps } from "@tanstack/react-router";
import { auditQueryOptions } from "../../features/audit";
import { ApiError } from "../../shared/api/client";

// 결과 리포트 화면은 4단계 화면 작업에서 만든다. 지금은 loader·쿼리·폴링 연결만 확인한다
export const Route = createFileRoute("/audits/$auditId")({
  loader: ({ context: { queryClient }, params: { auditId } }) =>
    queryClient.ensureQueryData(auditQueryOptions(auditId)),
  component: AuditPage,
  errorComponent: AuditError,
});

function AuditPage() {
  const { auditId } = Route.useParams();
  const { data: audit } = useSuspenseQuery(auditQueryOptions(auditId));
  return (
    <main className="p-8">
      <h1 className="text-2xl font-bold break-all">{audit.url}</h1>
      <p className="mt-2">상태: {audit.status}</p>
    </main>
  );
}

function AuditError({ error }: ErrorComponentProps) {
  const notFound = error instanceof ApiError && error.status === 404;
  return (
    <main className="p-8">
      <h1 className="text-xl font-bold">
        {notFound ? "측정을 찾을 수 없습니다" : "측정 결과를 불러오지 못했습니다"}
      </h1>
      <p className="mt-2">{error instanceof Error ? error.message : String(error)}</p>
    </main>
  );
}
