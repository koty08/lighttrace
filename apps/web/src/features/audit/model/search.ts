import { z } from "zod";

/** 리포트 화면의 search params. 링크를 공유하면 같은 탭과 펼친 행이 보인다 */
export const reportSearchSchema = z.object({
  /** 카테고리 탭 (예: accessibility). 없거나 측정에 없는 값이면 첫 카테고리 */
  category: z.string().optional().catch(undefined),
  /** 펼친 audit id (예: image-alt) */
  open: z.string().optional().catch(undefined),
});

export type ReportSearch = z.infer<typeof reportSearchSchema>;
