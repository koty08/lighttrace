import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate, useRouter } from "@tanstack/react-router";
import { authKeys } from "../../auth";
import { api, ApiError, unwrap } from "../../../shared/api/client";
import { auditKeys } from "./queryKeys";

/**
 * 측정을 요청하고 새 리포트로 이동한다. 응답(PENDING)을 캐시에 넣어 이동 직후 다시 조회하지 않는다.
 * 로그인한 줄 알았는데 세션이 끝나 있으면(401) 로그인 화면으로 보내고, 돌아오면 그 주소가 입력칸에 채워져 있다
 */
export function useCreateAudit() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const loginToRequest = useLoginToRequest();
  return useMutation({
    mutationFn: async (url: string) => unwrap(await api.POST("/api/v1/audits", { body: { url } })),
    onSuccess: async (audit) => {
      queryClient.setQueryData(auditKeys.detail(audit.id), audit);
      await navigate({ to: "/audits/$auditId", params: { auditId: audit.id } });
    },
    onError: async (error, url) => {
      if (isUnauthorized(error)) {
        queryClient.setQueryData(authKeys.me(), null);
        await loginToRequest(url);
      }
    },
  });
}

export function isUnauthorized(error: unknown): boolean {
  return error instanceof ApiError && error.status === 401;
}

/** 로그인 화면으로 보내고, 로그인한 뒤에는 그 주소가 채워진 측정 요청 화면으로 돌아오게 한다 */
export function useLoginToRequest() {
  const router = useRouter();
  return (url: string) =>
    router.navigate({
      to: "/login",
      search: { redirect: router.buildLocation({ to: "/", search: { url } }).href },
    });
}
