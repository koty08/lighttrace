import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { ApiError } from "../../../shared/api/client";
import { useCreateAudit } from "../api/mutations";

/** 스킴 없이 입력한 주소(example.com)는 https로 본다 */
function withScheme(value: string): string {
  return /^[a-z][a-z0-9+.-]*:\/\//i.test(value) ? value : `https://${value}`;
}

const schema = z.object({
  url: z
    .string()
    .trim()
    .min(1, "측정할 주소를 입력하세요")
    .transform(withScheme)
    .pipe(
      z.url({ protocol: /^https?$/, error: "http 또는 https로 시작하는 웹 주소를 입력하세요" }),
    ),
});

/** 상단 바의 측정 요청. 요청하면 새 리포트로 이동한다 */
export function AuditUrlForm() {
  const createAudit = useCreateAudit();
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<z.input<typeof schema>, unknown, z.output<typeof schema>>({
    resolver: zodResolver(schema),
    defaultValues: { url: "" },
  });

  const onSubmit = handleSubmit(({ url }) =>
    createAudit.mutate(url, {
      onError: (error) =>
        setError("url", {
          message:
            error instanceof ApiError ? (error.fieldErrors.url ?? error.message) : error.message,
        }),
    }),
  );

  const message = errors.url?.message;
  return (
    <form
      onSubmit={(event) => void onSubmit(event)}
      noValidate
      className="relative flex min-w-0 gap-2"
    >
      <label htmlFor="audit-url" className="sr-only">
        측정할 주소
      </label>
      <input
        id="audit-url"
        type="url"
        inputMode="url"
        autoComplete="url"
        placeholder="측정할 주소 (https://…)"
        aria-invalid={message ? true : undefined}
        aria-describedby={message ? "audit-url-error" : undefined}
        className="h-[34px] w-full min-w-0 rounded-[4px] border border-bar-line bg-bar-deep px-3 text-sm text-bar-ink placeholder:text-bar-muted focus-visible:outline-bar-ink sm:w-80"
        {...register("url")}
      />
      <button
        type="submit"
        disabled={createAudit.isPending}
        className="h-[34px] shrink-0 rounded-[4px] bg-bar-ink px-4 text-sm font-bold text-bar hover:bg-paper-raised focus-visible:outline-bar-ink disabled:opacity-70"
      >
        {createAudit.isPending ? "요청하는 중…" : "측정하기"}
      </button>
      {message && (
        <p
          id="audit-url-error"
          role="alert"
          className="absolute top-full right-0 z-10 mt-2 w-max max-w-[min(26rem,calc(100vw-2rem))] rounded-[4px] border border-debit bg-paper-raised px-3 py-2 text-[13px] text-debit shadow-[0_6px_16px_color-mix(in_srgb,var(--color-ink)_14%,transparent)]"
        >
          {message}
        </p>
      )}
    </form>
  );
}
