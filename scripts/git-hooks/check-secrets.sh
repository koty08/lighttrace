#!/usr/bin/env bash
# pre-commit: gitleaks로 스테이징된 변경에서 비밀값(API 키, 토큰, 비밀번호 등)을 찾는다.
# gitleaks가 없으면 설치 방법을 안내하고 검사 없이 통과시킨다.
set -u

if ! command -v gitleaks >/dev/null 2>&1; then
  cat >&2 <<'EOF'
[gitleaks] 설치되어 있지 않아 비밀값 검사를 건너뜁니다. 설치 후 다시 커밋하면 검사합니다 (v8.19 이상).
  Windows: winget install --id Gitleaks.Gitleaks  (또는 scoop install gitleaks)
  macOS:   brew install gitleaks
  그 밖:   https://github.com/gitleaks/gitleaks/releases
EOF
  exit 0
fi

if ! gitleaks git --pre-commit --staged --redact --verbose --no-banner; then
  cat >&2 <<'EOF'
[gitleaks] 스테이징된 변경에서 비밀값으로 보이는 내용을 찾았습니다 (위 File·Line·RuleID 참고).
  값을 지우고 환경 변수나 .env 파일(커밋 제외)로 옮긴 뒤 다시 git add 하세요.
  오탐이면 해당 줄 끝에 `gitleaks:allow` 주석을 달거나 .gitleaksignore에 Fingerprint를 추가하세요.
EOF
  exit 1
fi
