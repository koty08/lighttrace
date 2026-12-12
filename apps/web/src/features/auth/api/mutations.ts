import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";
import { api, ApiError, unwrap } from "../../../shared/api/client";
import { authKeys } from "./queryKeys";

/** 로그아웃하고 측정 요청 화면으로 간다 */
export function useLogout() {
  return useSignOut(async () => unwrap(await api.POST("/api/v1/auth/logout")));
}

/** 계정을 지우고 측정 요청 화면으로 간다. 요청한 측정의 리포트는 남는다 */
export function useWithdraw() {
  return useSignOut(async () => unwrap(await api.DELETE("/api/v1/me")));
}

function useSignOut(request: () => Promise<unknown>) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return useMutation({
    mutationFn: request,
    onSuccess: async () => {
      queryClient.setQueryData(authKeys.me(), null);
      await navigate({ to: "/" });
    },
    // 화면을 띄워 둔 사이 세션이 끝났으면 로그인하지 않은 상태로 바꾸고, 로그인하면 계정 화면으로 돌아오게 한다
    onError: async (error) => {
      if (error instanceof ApiError && error.status === 401) {
        queryClient.setQueryData(authKeys.me(), null);
        await navigate({ to: "/login", search: { redirect: "/account" } });
      }
    },
  });
}
