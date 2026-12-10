import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";
import { api, unwrap } from "../../../shared/api/client";
import { auditKeys } from "./queryKeys";

/** 측정을 요청하고 새 리포트로 이동한다. 응답(PENDING)을 캐시에 넣어 이동 직후 다시 조회하지 않는다 */
export function useCreateAudit() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return useMutation({
    mutationFn: async (url: string) => unwrap(await api.POST("/api/v1/audits", { body: { url } })),
    onSuccess: async (audit) => {
      queryClient.setQueryData(auditKeys.detail(audit.id), audit);
      await navigate({ to: "/audits/$auditId", params: { auditId: audit.id } });
    },
  });
}
