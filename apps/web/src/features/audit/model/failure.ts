/**
 * 측정 실패 원인 코드의 설명 (architecture.md 4.9). 사용자가 할 수 있는 일까지 적는다.
 * Lighthouse runtimeError 코드는 자주 나오는 것만 두고, 나머지는 기본 문구와 Lighthouse 메시지(error.message)로 보여 준다
 */
const FAILURE_DESCRIPTIONS: Record<string, string> = {
  BLOCKED_URL:
    "내부망이나 localhost로 연결되는 주소라 측정하지 않았습니다. 공개된 주소인지 확인하세요.",
  DNS_FAILURE: "주소의 호스트를 찾지 못했습니다. 주소에 오타가 없는지 확인하세요.",
  TIMEOUT:
    "제한 시간 안에 페이지 측정을 마치지 못했습니다. 페이지가 너무 오래 로딩되는지 확인하세요.",
  NO_RESULT: "Lighthouse가 결과를 돌려주지 않았습니다. 다시 측정해 보세요.",
  UNEXPECTED_ERROR: "측정 중 브라우저를 실행하거나 제어하지 못했습니다. 다시 측정해 보세요.",
  MEASUREMENT_ABORTED: "측정 작업이 반복해서 중단되어 처리를 멈췄습니다. 다시 측정해 보세요.",
  RESULT_REJECTED: "측정 결과를 저장하지 못했습니다. 다시 측정해 보세요.",
  PUBLISH_FAILED: "측정 요청을 작업 대기열에 넣지 못했습니다. 잠시 뒤 다시 측정해 보세요.",
  ERRORED_DOCUMENT_REQUEST:
    "페이지를 불러오지 못했습니다. 서버가 오류 응답을 돌려줬는지 확인하세요.",
  FAILED_DOCUMENT_REQUEST: "페이지에 연결하지 못했습니다. 주소와 서버 상태를 확인하세요.",
  PAGE_HUNG: "페이지가 응답하지 않아 측정을 끝내지 못했습니다.",
  NO_FCP:
    "페이지가 아무것도 그리지 않았습니다. 화면이 비어 있거나 로딩이 멈추지 않았는지 확인하세요.",
  NO_LCP: "가장 큰 콘텐츠가 그려지지 않아 성능 지표를 계산하지 못했습니다.",
  NOT_HTML: "HTML 문서가 아닌 주소라 측정하지 못했습니다. 페이지 주소인지 확인하세요.",
  TARGET_CRASHED: "측정 중 브라우저 탭이 멈췄습니다. 페이지가 메모리를 지나치게 쓰는지 확인하세요.",
  PROTOCOL_TIMEOUT: "브라우저가 제때 응답하지 않아 측정을 끝내지 못했습니다. 다시 측정해 보세요.",
  CHROME_INTERSTITIAL_ERROR: "브라우저 경고 화면(인증서 오류 등)이 떠서 페이지를 열지 못했습니다.",
  INSECURE_DOCUMENT_REQUEST: "보안 연결(인증서)에 문제가 있어 페이지를 열지 못했습니다.",
};

const FALLBACK = "측정하지 못했습니다. 다시 측정해 보세요.";

export function describeFailure(code: string): string {
  return FAILURE_DESCRIPTIONS[code] ?? FALLBACK;
}
