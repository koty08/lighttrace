import { useQuery } from "@tanstack/react-query";
import { providersQueryOptions } from "../api/queries";
import { ProviderButton } from "./ProviderButton";

/** api가 로그인에 실패해 돌려보낼 때 붙이는 사유(api의 SecurityConfig, AuthController) */
const ERROR_MESSAGES: Record<string, string> = {
  oauth: "로그인하지 못했습니다. 다시 시도해 주세요.",
  unavailable: "이 방법으로는 지금 로그인할 수 없습니다. 다른 방법으로 로그인해 주세요.",
};

interface LoginPageProps {
  /** 로그인 뒤 돌아갈 web 경로 (검사를 마친 값) */
  redirect: string | undefined;
  error: string | undefined;
}

/**
 * 로그인. 가입 화면은 따로 없고 첫 로그인이 가입이다. 측정 요청 화면과 같은 왼쪽 단 자리에 둔다.
 * 공급자 목록은 loader가 미리 불러 두지만, 받지 못해도 화면은 그려 오류 안내를 보여 준다
 */
export function LoginPage({ redirect, error }: LoginPageProps) {
  const providers = useQuery(providersQueryOptions);
  const errorMessage =
    error === undefined ? undefined : (ERROR_MESSAGES[error] ?? ERROR_MESSAGES.oauth);

  return (
    <div className="px-4 py-10 sm:px-8 lg:py-12">
      <section className="max-w-[380px]">
        <h1 className="text-2xl font-bold tracking-[-0.01em]">로그인</h1>
        <p className="mt-1.5 text-[13px] leading-relaxed text-ink-muted">
          측정을 요청하려면 로그인하세요. 처음이면 계정이 만들어지고, 공급자에 등록된 이름만
          저장합니다.
        </p>
        {errorMessage && (
          <p role="alert" className="mt-4 text-[13px] text-debit">
            {errorMessage}
          </p>
        )}
        {providers.isPending ? (
          <p className="mt-6 text-[13px] text-ink-muted">로그인 방법을 불러오는 중…</p>
        ) : providers.data && providers.data.length > 0 ? (
          <ul className="mt-6 flex flex-col gap-2.5">
            {providers.data.map((provider) => (
              <li key={provider.id}>
                <ProviderButton provider={provider} redirect={redirect} />
              </li>
            ))}
          </ul>
        ) : (
          <p className="mt-6 text-[13px] text-ink-muted">
            지금은 로그인할 수 없습니다. 잠시 뒤 다시 시도해 주세요.
          </p>
        )}
      </section>
    </div>
  );
}
