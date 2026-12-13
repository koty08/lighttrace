import { Link, useRouterState } from "@tanstack/react-router";
import { useMe } from "../../auth";
import { ApiError } from "../../../shared/api/client";
import { isUnauthorized } from "../api/errors";
import { useCreateAudit } from "../api/mutations";

const INK_BUTTON =
  "mt-3 block h-8 w-max rounded-[4px] bg-ink px-3.5 text-[13px] leading-8 font-semibold text-paper hover:bg-ink/85 disabled:opacity-60";

/**
 * 같은 주소를 다시 측정하고 새 리포트로 옮긴다. 서버가 주소를 거부하면 그 이유(필드 오류)를 보여 준다.
 * 로그인하지 않았으면 로그인한 뒤 이 리포트로 돌아오는 링크다
 */
export function Remeasure({ url }: { url: string }) {
  const me = useMe();
  const here = useRouterState({ select: (state) => state.location.href });
  const createAudit = useCreateAudit();
  const error = createAudit.error;
  if (!me) {
    return (
      <Link to="/login" search={{ redirect: here }} className={INK_BUTTON}>
        로그인하고 다시 측정
      </Link>
    );
  }
  return (
    <>
      <button
        type="button"
        disabled={createAudit.isPending}
        onClick={() => createAudit.mutate(url)}
        className={INK_BUTTON}
      >
        {createAudit.isPending ? "요청하는 중…" : "다시 측정"}
      </button>
      {error && !isUnauthorized(error) && (
        <span role="alert" className="mt-2 block text-xs text-debit">
          {error instanceof ApiError ? (error.fieldErrors.url ?? error.message) : error.message}
        </span>
      )}
    </>
  );
}
