import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { useMe } from "../../auth";
import { ApiError } from "../../../shared/api/client";
import { isUnauthorized } from "../api/errors";
import { useCreateAudit, useLoginToRequest } from "../api/mutations";

/** 스킴 없이 입력한 주소(example.com)는 https로 본다 */
function withScheme(value: string): string {
  return /^[a-z][a-z0-9+.-]*:\/\//i.test(value) ? value : `https://${value}`;
}

const schema = z.object({
  url: z
    .string()
    .trim()
    .min(1, "측정할 주소를 입력하세요")
    // Chromium의 URL 해석은 호스트의 공백을 %20으로 바꿔 받아들인다(jsdom·Node는 거부). 브라우저와 상관없이 먼저 막는다
    .refine(
      (value) => !/\s/.test(value),
      "주소에 공백이 들어 있습니다. 공백을 지우고 다시 입력하세요",
    )
    .transform(withScheme)
    .pipe(
      z.url({ protocol: /^https?$/, error: "http 또는 https로 시작하는 웹 주소를 입력하세요" }),
    ),
});

interface AuditUrlFormProps {
  /**
   * bar: 상단 바의 작은 입력(오류는 입력칸 아래 떠 있는 상자). page: 측정 요청 화면의 큰 입력(오류는 입력칸 바로 아래 글자).
   * page는 이름표를 화면 제목이 맡으므로 입력칸 id를 받아 제목의 label이 가리키게 한다
   */
  variant?: "bar" | "page";
  inputId?: string;
  /** 처음 채워 둘 주소 (로그인하고 돌아온 경우) */
  initialUrl?: string;
}

/**
 * 측정 요청. 요청하면 새 리포트로 이동하고, 거부되면 그 이유를 입력칸에 붙인다.
 * 로그인하지 않았으면 주소 형식만 검사한 뒤 로그인 화면으로 보낸다
 */
export function AuditUrlForm({
  variant = "bar",
  inputId = "audit-url",
  initialUrl = "",
}: AuditUrlFormProps) {
  const me = useMe();
  const createAudit = useCreateAudit();
  const loginToRequest = useLoginToRequest();
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<z.input<typeof schema>, unknown, z.output<typeof schema>>({
    resolver: zodResolver(schema),
    defaultValues: { url: initialUrl },
  });

  const onSubmit = handleSubmit(async ({ url }) => {
    if (!me) {
      await loginToRequest(url);
      return;
    }
    createAudit.mutate(url, {
      onError: (error) => {
        // 세션이 끝난 경우는 useCreateAudit이 로그인 화면으로 보낸다
        if (isUnauthorized(error)) {
          return;
        }
        setError("url", {
          message:
            error instanceof ApiError ? (error.fieldErrors.url ?? error.message) : error.message,
        });
      },
    });
  });

  const message = errors.url?.message;
  const errorId = `${inputId}-error`;
  const input = {
    id: inputId,
    type: "url",
    inputMode: "url",
    autoComplete: "url",
    "aria-invalid": message ? true : undefined,
    "aria-describedby": message ? errorId : undefined,
    ...register("url"),
  } as const;
  const submitLabel = createAudit.isPending ? "요청하는 중…" : "측정하기";

  if (variant === "page") {
    return (
      <form onSubmit={(event) => void onSubmit(event)} noValidate className="mt-4">
        <div className="flex gap-2">
          <input
            {...input}
            placeholder="https://example.com"
            className="h-12 w-full min-w-0 rounded-[4px] border border-ink bg-paper-raised px-3.5 text-base text-ink placeholder:text-ink-soft aria-invalid:border-debit"
          />
          <button
            type="submit"
            disabled={createAudit.isPending}
            className="h-12 shrink-0 rounded-[4px] bg-ink px-5 text-base font-bold text-paper hover:bg-ink/85 disabled:opacity-60"
          >
            {submitLabel}
          </button>
        </div>
        {message && (
          <p id={errorId} role="alert" className="mt-2 text-[13px] text-debit">
            {message}
          </p>
        )}
      </form>
    );
  }

  return (
    <form
      onSubmit={(event) => void onSubmit(event)}
      noValidate
      className="relative flex min-w-0 gap-2"
    >
      <label htmlFor={inputId} className="sr-only">
        측정할 주소
      </label>
      <input
        {...input}
        placeholder="측정할 주소 (https://…)"
        className="h-[34px] w-full min-w-0 rounded-[4px] border border-bar-line bg-bar-deep px-3 text-sm text-bar-ink placeholder:text-bar-muted focus-visible:outline-bar-ink sm:w-80"
      />
      <button
        type="submit"
        disabled={createAudit.isPending}
        className="h-[34px] shrink-0 rounded-[4px] bg-bar-ink px-4 text-sm font-bold text-bar hover:bg-paper-raised focus-visible:outline-bar-ink disabled:opacity-70"
      >
        {submitLabel}
      </button>
      {message && (
        <p
          id={errorId}
          role="alert"
          className="absolute top-full right-0 z-10 mt-2 w-max max-w-[min(26rem,calc(100vw-2rem))] rounded-[4px] border border-debit bg-paper-raised px-3 py-2 text-[13px] text-debit shadow-[0_6px_16px_color-mix(in_srgb,var(--color-ink)_14%,transparent)]"
        >
          {message}
        </p>
      )}
    </form>
  );
}
