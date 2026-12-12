import { useRef } from "react";
import { useLogout, useWithdraw } from "../api/mutations";
import type { Me } from "../api/queries";

const OUTLINE_BUTTON =
  "h-[34px] rounded-[4px] border border-ink px-3.5 text-sm text-ink hover:bg-ink hover:text-paper disabled:opacity-60";

/** 계정: 이름과 로그인 방법, 로그아웃, 계정 삭제 */
export function AccountPage({ me }: { me: Me }) {
  const logout = useLogout();
  return (
    <div className="px-4 py-10 sm:px-8 lg:py-12">
      <section className="max-w-[480px]">
        <h1 className="text-2xl font-bold tracking-[-0.01em]">계정</h1>
        <dl className="mt-6 grid grid-cols-[6rem_minmax(0,1fr)] border-t border-rule text-sm">
          <dt className="border-b border-rule-soft py-[11px] text-ink-muted">이름</dt>
          <dd className="border-b border-rule-soft py-[11px] font-semibold">{me.name}</dd>
          <dt className="border-b border-rule py-[11px] text-ink-muted">로그인 방법</dt>
          <dd className="border-b border-rule py-[11px]">{me.providerName}</dd>
        </dl>
        <button
          type="button"
          disabled={logout.isPending}
          onClick={() => logout.mutate()}
          className={`mt-4 ${OUTLINE_BUTTON}`}
        >
          {logout.isPending ? "로그아웃하는 중…" : "로그아웃"}
        </button>
        {logout.error && (
          <p role="alert" className="mt-2 text-[13px] text-debit">
            {logout.error.message}
          </p>
        )}
      </section>
      <DeleteAccount />
    </div>
  );
}

/**
 * 계정 삭제. 되돌릴 수 없어 네이티브 dialog로 한 번 더 묻는다. 처음 포커스는 취소에 두고,
 * 닫으면 브라우저가 포커스를 삭제 버튼으로 돌려놓는다
 */
function DeleteAccount() {
  const dialog = useRef<HTMLDialogElement>(null);
  const cancel = useRef<HTMLButtonElement>(null);
  const withdraw = useWithdraw();
  return (
    <section aria-labelledby="delete-account-heading" className="mt-12 max-w-[480px]">
      <h2 id="delete-account-heading" className="text-base font-bold">
        계정 삭제
      </h2>
      <p className="mt-1.5 text-[13px] leading-relaxed text-ink-muted">
        계정과 로그인 정보를 지웁니다. 요청한 측정의 리포트 링크는 그대로 열립니다.
      </p>
      <button
        type="button"
        onClick={() => {
          dialog.current?.showModal();
          // React의 autoFocus는 dialog가 열릴 때가 아니라 처음 그릴 때 포커스를 옮기므로 직접 옮긴다
          cancel.current?.focus();
        }}
        className={`mt-3 ${OUTLINE_BUTTON}`}
      >
        계정 삭제
      </button>
      <dialog
        ref={dialog}
        aria-labelledby="delete-account-dialog-heading"
        aria-describedby="delete-account-dialog-description"
        onClose={() => withdraw.reset()}
        className="m-auto w-[min(26rem,calc(100vw-2rem))] rounded-[4px] border border-rule bg-paper-raised p-6 text-ink shadow-[0_6px_16px_color-mix(in_srgb,var(--color-ink)_14%,transparent)] backdrop:bg-ink/40"
      >
        <h2 id="delete-account-dialog-heading" className="text-base font-bold">
          계정을 삭제할까요?
        </h2>
        <p
          id="delete-account-dialog-description"
          className="mt-2 text-[13px] leading-relaxed text-ink-muted"
        >
          삭제하면 되돌릴 수 없습니다. 같은 공급자로 다시 로그인하면 새 계정이 만들어집니다. 요청한
          측정의 리포트 링크는 그대로 열립니다.
        </p>
        {withdraw.error && (
          <p role="alert" className="mt-3 text-[13px] text-debit">
            {withdraw.error.message}
          </p>
        )}
        <div className="mt-6 flex justify-end gap-2">
          <button
            ref={cancel}
            type="button"
            onClick={() => dialog.current?.close()}
            className={OUTLINE_BUTTON}
          >
            취소
          </button>
          <button
            type="button"
            disabled={withdraw.isPending}
            onClick={() => withdraw.mutate()}
            className="h-[34px] rounded-[4px] bg-ink px-3.5 text-sm font-semibold text-paper hover:bg-ink/85 disabled:opacity-60"
          >
            {withdraw.isPending ? "삭제하는 중…" : "계정 삭제"}
          </button>
        </div>
      </dialog>
    </section>
  );
}
