#!/usr/bin/env bash
# pre-commit: 5MB를 넘는 파일이 스테이징되면 커밋을 막는다.
# 작업 트리가 아니라 스테이징된 내용(인덱스의 blob)의 크기를 잰다.
set -u

limit=$((5 * 1024 * 1024))

blocked=0
while IFS= read -r -d '' path; do
  size="$(git cat-file -s ":$path" 2>/dev/null)" || continue
  if [ "$size" -gt "$limit" ]; then
    mb="$(awk -v s="$size" 'BEGIN { printf "%.1f", s / 1024 / 1024 }')"
    echo "차단: $path — 파일 크기 ${mb}MB가 제한(5MB)을 넘습니다" >&2
    blocked=1
  fi
done < <(git diff --cached --name-only --diff-filter=ACMR -z)

if [ "$blocked" -ne 0 ]; then
  echo "큰 파일은 저장소에 넣지 말고 .gitignore에 추가하거나 다른 저장소를 쓰세요. 스테이징 해제: git restore --staged <파일>" >&2
  exit 1
fi
