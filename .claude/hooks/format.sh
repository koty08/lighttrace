#!/usr/bin/env bash
# PostToolUse(Edit|Write) 훅: 수정된 파일을 Prettier로 포맷한다.
# 대상: apps/web, apps/worker, packages/schema, packages/kwcag 안의 ts/tsx/json/md. 나머지(apps/api의 Java 등)는 건너뛴다.
# 포맷에 실패해도(작성 중인 코드의 문법 오류 등) 작업을 막지 않는다. 오류는 Stop 훅의 타입 검사가 잡는다.
set -u

root="${CLAUDE_PROJECT_DIR:-$(pwd)}"

file="$(jq -r '.tool_input.file_path // empty' | tr -d '\r')"
[ -n "$file" ] || exit 0

# Windows(Git Bash)에서는 C:\... 경로가 오므로 C:/... 형태로 맞춘다
if command -v cygpath >/dev/null 2>&1; then
  file="$(cygpath -m "$file")"
  root="$(cygpath -m "$root")"
fi

rel="${file#"$root"/}"
[ "$rel" != "$file" ] || exit 0 # 저장소 밖의 파일

case "$rel" in
  apps/web/* | apps/worker/* | packages/schema/* | packages/kwcag/*) ;;
  *) exit 0 ;;
esac

case "$rel" in
  *.ts | *.tsx | *.json | *.md) ;;
  *) exit 0 ;;
esac

[ -f "$root/$rel" ] || exit 0

prettier="$root/node_modules/.bin/prettier"
[ -x "$prettier" ] || exit 0 # pnpm install 전

# 루트에서 실행해야 .prettierrc와 .prettierignore가 적용된다
cd "$root" || exit 0
if ! out="$("$prettier" --write --no-color --log-level warn "$rel" 2>&1)"; then
  echo "prettier 포맷 실패: $rel" >&2
  echo "$out" | tail -n 20 >&2
fi
exit 0
