import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate, useRouter } from "@tanstack/react-router";
import { authKeys } from "../../auth";
import { api, unwrap } from "../../../shared/api/client";
import { isUnauthorized } from "./errors";
import { auditHistoryQueryOptions } from "./queries";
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
      // 곧 떠날 화면이라 지금 다시 받지 않고, 측정 요청 화면으로 돌아올 때 새로 받게 한다
      void queryClient.invalidateQueries({ queryKey: auditKeys.history(), refetchType: "none" });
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

/**
 * 내 기록에서만 뺀다. 측정은 남아 리포트 링크가 계속 열린다.
 * 여러 줄을 연달아 지울 수 있어 mutation의 error(마지막 호출만 담는다) 대신 실패마다 onFailure를 부른다
 */
export function useRemoveFromHistory({
  onFailure,
}: {
  onFailure: (id: string, error: Error) => void;
}) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.DELETE("/api/v1/me/audits/{id}", { params: { path: { id } } })),
    onSuccess: (_data, id) => {
      const { queryKey } = auditHistoryQueryOptions;
      queryClient.setQueryData(queryKey, (audits) => audits?.filter((audit) => audit.id !== id));
      // 다시 받아 20건 밖에 있던 측정을 빈자리로 올린다. 이때 지우기 전에 보낸 조회(폴링)를 취소하므로,
      // 그 응답이 뒤늦게 와서 지운 줄을 되살리지 않는다 (invalidateQueries의 cancelRefetch 기본값)
      void queryClient.invalidateQueries({ queryKey });
    },
    onError: async (error, id) => {
      if (isUnauthorized(error)) {
        queryClient.setQueryData(authKeys.me(), null);
        await navigate({ to: "/login", search: { redirect: "/" } });
        return;
      }
      onFailure(id, error);
    },
  });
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
