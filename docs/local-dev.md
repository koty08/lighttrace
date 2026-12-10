# 로컬에서 전체 서비스 한 번에 띄우기 (검토 중)

지금은 로컬에서 흐름 전체를 확인하려면 터미널 네 개를 따로 띄운다. 이것을 명령 하나로 띄우고 관리하는 방법을 정리한다. 아직 정하지 않았다.

## 지금 방식

레포 루트 기준이다.

1. 인프라: `pnpm infra:up` (RabbitMQ, PostgreSQL)
2. api: apps/api에서 `./gradlew bootRun` (Windows PowerShell은 `.\gradlew.bat bootRun`). `GET /actuator/health`가 `UP`이면 준비된 것이다
3. worker: `pnpm --filter @lighttrace/worker dev` (로컬 Chrome, Node 22.19 이상)
4. web: `pnpm --filter @lighttrace/web dev` (http://localhost:5173, `/api`는 8080으로 프록시)

순서 제약

- api는 인프라가 준비된 뒤에 떠야 한다 (DB 연결, 큐 선언)
- worker는 api가 큐를 선언할 때까지 재시도하므로 api보다 먼저 떠도 된다 (architecture.md 3절 큐 토폴로지)
- web은 아무 때나 떠도 된다. api가 없으면 요청만 실패한다

걸리는 점: api는 Gradle 프로젝트라 pnpm workspace 패키지가 아니다(루트 CLAUDE.md). workspace 패키지만 다루는 도구는 api를 그대로 실행하지 못한다.

## 선택지

| 방법                     | 하는 일                                                                                                                                      | 이 레포에서                                                                                                                                                  |
| ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Turborepo (`turbo dev`)  | workspace 패키지의 `dev`를 함께 실행하고, 패키지별 로그를 TUI에서 골라 본다. 본래 강점은 빌드·테스트 결과 캐시                               | api를 넣으려면 `apps/api`에 래퍼 `package.json`을 둬야 해서 "api는 workspace 밖"이라는 구조와 어긋난다. 개발 서버 실행만을 위해 넣기에는 무겁다             |
| concurrently             | 루트 스크립트 하나로 여러 명령을 한 터미널에서 이름·색으로 구분해 띄우고 Ctrl+C로 함께 끈다                                                  | 가장 간단하다. 로그가 한 화면에 섞이고, 하나만 다시 띄우기 어렵다                                                                                            |
| mprocs                   | 설정 파일(`mprocs.yaml`)에 적은 프로세스를 터미널 TUI에서 창마다 보여 주고, 하나씩 재시작·중지한다                                          | Windows에서 돌고 npm devDependency로 설치된다. 명령만 적으면 되므로 Gradle과 pnpm을 섞어도 구조를 바꿀 필요가 없다                                            |
| docker compose에 앱 포함 | api·worker·web도 컨테이너로 띄운다 (compose profile)                                                                                         | 처음 worker 이미지 빌드(Chromium 포함)가 몇 분 걸리고 코드를 고칠 때마다 다시 빌드해야 해서 개발 중 확인용으로는 느리다. 배포 환경 재현용으로는 쓸 만하다    |

## 추천: mprocs

- api만 다시 띄우거나 worker 로그만 보는 일이 잦아서, 프로세스를 하나씩 관리할 수 있는 쪽이 낫다
- 구성안
  - `mprocs.yaml`: 인프라(`docker compose -f infra/docker-compose.yml up -d --wait`), api(`gradlew bootRun`), worker, web
  - 루트 `package.json`에 `dev:all` 스크립트
  - 루트 CLAUDE.md 명령어 절에 추가
- Windows와 macOS·Linux의 Gradle 실행 명령(`gradlew.bat` / `./gradlew`)이 달라서, 설정에서 OS별로 나누거나 api 명령을 pnpm 스크립트로 감싸야 한다

## Turborepo는 나중에

빌드·테스트 캐시가 필요해지는 CI 구성(7단계) 때 다시 본다. 그때도 api를 workspace에 넣을지가 먼저 정할 문제다.
