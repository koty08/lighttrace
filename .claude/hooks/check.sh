#!/usr/bin/env bash
# Stop 훅: 커밋되지 않은 변경이 있는 앱만 골라 타입 검사와 단위 테스트를 실행한다.
#   apps/web, apps/worker, packages/schema, packages/kwcag: typecheck + test (vitest는 watch 없이 1회)
#   packages/kwcag가 바뀌면 매핑을 설치된 Lighthouse와 비교하는 apps/worker와 매핑을 읽는 apps/api도 검사한다
#   apps/api: ./gradlew test (단위 테스트만. @Tag("integration")은 integrationTest 태스크로 분리됨)
# 실패하면 실패한 검사의 출력 마지막 50줄을 stderr로 내보내고 exit 2 (Claude가 이어서 고친다).
set -u

input="$(cat)"
active="$(printf '%s' "$input" | jq -r '.stop_hook_active // false' 2>/dev/null | tr -d '\r')"
# 이미 Stop 훅 때문에 이어서 작업한 뒤라면 다시 막지 않는다 (무한 반복 방지)
[ "$active" = "true" ] && exit 0

root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
cd "$root" || exit 0

# 변경(추적 안 되는 새 파일 포함)된 경로. 이름 변경은 "old -> new"에서 new를 쓴다.
# 문서(*.md)만 바뀐 경우에는 검사하지 않는다.
changed="$(git -c core.quotepath=off status --porcelain --untracked-files=all |
  cut -c4- | sed 's/.* -> //; s/^"//; s/"$//' | grep -v '\.md$')"
[ -n "$changed" ] || exit 0

has_changes() { printf '%s\n' "$changed" | grep -q "^$1/"; }

logdir="$(mktemp -d)"
trap 'rm -rf "$logdir"' EXIT
failed=()

run() { # run <이름> <명령...>
  local name="$1"
  shift
  local log="$logdir/$(printf '%s' "$name" | tr ' /:' '___').log"
  if ! "$@" >"$log" 2>&1; then
    failed+=("$name|$log")
  fi
}

# vitest가 watch 모드로 들어가지 않게 한다
export CI=true

for pkg in apps/web apps/worker packages/schema packages/kwcag; do
  has_changes "$pkg" || { [ "$pkg" = apps/worker ] && has_changes packages/kwcag; } || continue
  run "$pkg: typecheck" pnpm --dir "$pkg" run typecheck
  run "$pkg: test" pnpm --dir "$pkg" run test
done

if has_changes apps/api || has_changes packages/kwcag; then
  run "apps/api: test" bash -c 'cd apps/api && ./gradlew test --console=plain'
fi

[ ${#failed[@]} -eq 0 ] && exit 0

{
  for entry in "${failed[@]}"; do
    name="${entry%%|*}"
    log="${entry#*|}"
    echo "=== 실패: $name (마지막 50줄) ==="
    tail -n 50 "$log"
    echo
  done
} >&2
exit 2
