import { z } from "zod";
import { redirectSchema } from "./redirect";

/** 로그인 화면의 search params */
export const loginSearchSchema = z.object({
  /** 로그인 뒤 돌아갈 web 경로. 같은 출처의 경로가 아니면 버린다 */
  redirect: redirectSchema,
  /** api가 로그인에 실패해 돌려보낼 때 붙이는 사유 (oauth, unavailable) */
  error: z.string().max(64).optional().catch(undefined),
});
