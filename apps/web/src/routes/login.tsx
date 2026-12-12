import { createFileRoute, redirect } from "@tanstack/react-router";
import {
  LoginPage,
  loginSearchSchema,
  meQueryOptions,
  providersQueryOptions,
} from "../features/auth";

export const Route = createFileRoute("/login")({
  validateSearch: loginSearchSchema,
  // 이미 로그인했으면 돌아갈 곳으로 바로 보낸다
  beforeLoad: async ({ context: { queryClient }, search }) => {
    const me = await queryClient.ensureQueryData(meQueryOptions).catch(() => null);
    if (me) {
      throw redirect({ href: search.redirect ?? "/" });
    }
  },
  // 공급자 목록을 받지 못해도 화면은 그린다 (LoginPage가 안내한다)
  loader: ({ context: { queryClient } }) => queryClient.prefetchQuery(providersQueryOptions),
  component: Login,
});

function Login() {
  const { redirect: redirectTo, error } = Route.useSearch();
  return <LoginPage redirect={redirectTo} error={error} />;
}
