#!/usr/bin/env bash
# pre-commit: 비밀값이 들어 있을 수 있는 파일이 스테이징되면 커밋을 막는다.
#   .env* (.env.example 제외), *.pem, *.key, application-local.*
# 이미 추적 중인 파일을 지우는 커밋은 막지 않는다 (--diff-filter=ACMR).
set -u

blocked=0
while IFS= read -r -d '' path; do
  name="${path##*/}"
  reason=""
  case "$name" in
    .env.example) ;;
    .env*) reason="환경 변수 파일(.env*)은 비밀값이 들어 있을 수 있습니다. 예시는 .env.example로 커밋하세요" ;;
    *.pem) reason="인증서·개인 키 파일(*.pem)입니다" ;;
    *.key) reason="개인 키 파일(*.key)입니다" ;;
    application-local.*) reason="로컬 전용 Spring 설정(application-local.*)입니다" ;;
  esac
  if [ -n "$reason" ]; then
    echo "차단: $path — $reason" >&2
    blocked=1
  fi
done < <(git diff --cached --name-only --diff-filter=ACMR -z)

if [ "$blocked" -ne 0 ]; then
  echo "위 파일을 스테이징에서 빼세요: git restore --staged <파일>" >&2
  exit 1
fi
