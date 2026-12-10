import { useSuspenseQuery } from "@tanstack/react-query";
import { createFileRoute, Link } from "@tanstack/react-router";
import type { ErrorComponentProps } from "@tanstack/react-router";
import { AuditReport, auditQueryOptions, reportSearchSchema } from "../../features/audit";
import { ApiError } from "../../shared/api/client";

export const Route = createFileRoute("/audits/$auditId")({
  validateSearch: reportSearchSchema,
  loader: ({ context: { queryClient }, params: { auditId } }) =>
    queryClient.ensureQueryData(auditQueryOptions(auditId)),
  component: AuditPage,
  errorComponent: AuditError,
});

function AuditPage() {
  const { auditId } = Route.useParams();
  const search = Route.useSearch();
  const { data: audit } = useSuspenseQuery(auditQueryOptions(auditId));
  return <AuditReport audit={audit} search={search} />;
}

function AuditError({ error }: ErrorComponentProps) {
  const notFound = error instanceof ApiError && error.status === 404;
  return (
    <div className="px-4 py-10 sm:px-8">
      <h1 className="text-2xl font-bold">
        {notFound ? "측정을 찾을 수 없습니다" : "측정 결과를 불러오지 못했습니다"}
      </h1>
      <p className="mt-2 text-ink-muted">
        {error instanceof Error ? error.message : String(error)}
      </p>
      {notFound && (
        <p className="mt-1 text-ink-muted">
          주소가 잘못됐거나 지워진 측정입니다. 위 입력란에서 새로 측정할 수 있습니다.
        </p>
      )}
      <p className="mt-4">
        <Link to="/" className="underline hover:no-underline">
          처음으로 돌아가기
        </Link>
      </p>
    </div>
  );
}
