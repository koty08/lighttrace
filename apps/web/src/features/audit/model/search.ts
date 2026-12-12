import { z } from "zod";

/** 리포트 화면의 search params. 링크를 공유하면 같은 탭과 펼친 행이 보인다 */
export const reportSearchSchema = z.object({
  /** 카테고리 탭 (예: accessibility). 없거나 측정에 없는 값이면 첫 카테고리 */
  category: z.string().optional().catch(undefined),
  /** 펼친 audit id (예: image-alt) */
  open: z.string().optional().catch(undefined),
});

export type ReportSearch = z.infer<typeof reportSearchSchema>;

/** 측정 요청 화면의 search params. 로그인하러 갔다가 돌아오면 입력했던 주소가 채워져 있다 */
export const requestSearchSchema = z.object({
  /** 입력칸에 채울 주소. 측정은 사용자가 측정하기를 눌러야 시작한다 */
  url: z.string().max(2048).optional().catch(undefined),
});
