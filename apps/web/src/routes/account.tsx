import { createFileRoute, redirect } from "@tanstack/react-router";
import { AccountPage, meQueryOptions, useMe } from "../features/auth";

export const Route = createFileRoute("/account")({
  // 로그인하지 않았으면 로그인한 뒤 이 화면으로 돌아오게 한다
  beforeLoad: async ({ context: { queryClient }, location }) => {
    const me = await queryClient.ensureQueryData(meQueryOptions).catch(() => null);
    if (!me) {
      throw redirect({ to: "/login", search: { redirect: location.href } });
    }
  },
  component: Account,
});

function Account() {
  const me = useMe();
  // 로그아웃·탈퇴 직후 측정 요청 화면으로 옮겨 가는 동안에는 그리지 않는다
  return me ? <AccountPage me={me} /> : null;
}
