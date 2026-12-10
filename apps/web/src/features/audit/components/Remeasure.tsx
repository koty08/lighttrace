import { ApiError } from "../../../shared/api/client";
import { useCreateAudit } from "../api/mutations";

/** 같은 주소를 다시 측정하고 새 리포트로 옮긴다. 서버가 주소를 거부하면 그 이유(필드 오류)를 보여 준다 */
export function Remeasure({ url }: { url: string }) {
  const createAudit = useCreateAudit();
  const error = createAudit.error;
  return (
    <>
      <button
        type="button"
        disabled={createAudit.isPending}
        onClick={() => createAudit.mutate(url)}
        className="mt-3 block h-8 rounded-[4px] bg-ink px-3.5 text-[13px] font-semibold text-paper hover:bg-ink/85 disabled:opacity-60"
      >
        {createAudit.isPending ? "요청하는 중…" : "다시 측정"}
      </button>
      {error && (
        <span role="alert" className="mt-2 block text-xs text-debit">
          {error instanceof ApiError ? (error.fieldErrors.url ?? error.message) : error.message}
        </span>
      )}
    </>
  );
}
