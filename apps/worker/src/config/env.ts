// 환경 변수로 받는 실행 설정. 기본값은 infra/docker-compose.yml의 로컬 개발 값이다.

function readPositiveInt(name: string, fallback: number): number {
  const raw = process.env[name];
  if (raw === undefined || raw === "") return fallback;
  const value = Number(raw);
  if (!Number.isInteger(value) || value <= 0) {
    throw new Error(`${name}는 양의 정수여야 합니다: ${raw}`);
  }
  return value;
}

function readList(name: string): string[] {
  return (process.env[name] ?? "")
    .split(",")
    .map((item) => item.trim().toLowerCase())
    .filter((item) => item !== "");
}

export interface WorkerEnv {
  /** RabbitMQ 접속 주소 */
  amqpUrl: string;
  /** Lighthouse 측정 1회의 제한 시간 (ms). 넘기면 Chrome을 종료하고 실패로 처리한다 */
  auditTimeoutMs: number;
  /** performance를 요청했을 때 잴 횟수. 이 중 성능 점수가 가운데인 실행을 저장한다 */
  auditRuns: number;
  /** URL 검사를 건너뛰는 호스트 이름 (쉼표 구분). 테스트에서 사설망 측정 대상을 허용할 때만 쓴다 */
  urlAllowedHosts: string[];
}

export function loadEnv(): WorkerEnv {
  return {
    amqpUrl: process.env.AMQP_URL ?? "amqp://lighttrace:lighttrace@localhost:5672",
    auditTimeoutMs: readPositiveInt("AUDIT_TIMEOUT_MS", 120_000),
    auditRuns: readPositiveInt("AUDIT_RUNS", 3),
    urlAllowedHosts: readList("URL_ALLOWED_HOSTS"),
  };
}
