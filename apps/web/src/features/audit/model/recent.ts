/**
 * 최근 측정 표의 한 줄. 아직 어디에도 저장하지 않는다: 계정과 DB가 생길 때 서버 목록에서 채운다
 * (docs/architecture.md 4.6). 공유 링크로 연 남의 측정은 넣지 않는다
 */
export interface RecentAudit {
  id: string;
  url: string;
  /** ISO 시각 */
  requestedAt: string;
  result:
    | { status: "COMPLETED"; accessibility: number | null; performance: number | null }
    | { status: "FAILED"; errorCode: string | null }
    /** 결과를 아직 확인하지 않은 측정. 끝났는지 모르므로 "측정 중"이라고 쓰지 않는다 */
    | { status: "UNSEEN" };
}
