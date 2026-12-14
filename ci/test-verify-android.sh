#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/bin"
cat >"$tmp/bin/gradle" <<'MOCK'
#!/usr/bin/env bash
n=0
if [[ -f "$COUNT" ]]; then read -r n <"$COUNT"; fi
n=$((n+1))
printf '%s\n' "$n" >"$COUNT"
case "$SCENARIO" in
  success) exit 0 ;;
  recover) if [[ "$n" -gt 1 ]]; then exit 0; fi ;;
  persistent) ;;
  compile)
    echo '> Task :app:compileDebugKotlin FAILED'
    echo 'Could not resolve dependency: Received status code 429 from server: Too Many Requests'
    exit 9 ;;
  other) echo 'Unrelated failure'; exit 7 ;;
esac
echo 'Could not resolve dependency: Received status code 429 from server: Too Many Requests'
exit 6
MOCK
printf '#!/usr/bin/env bash\nexit 0\n' >"$tmp/bin/sleep"
chmod +x "$tmp/bin/gradle" "$tmp/bin/sleep"
export PATH="$tmp/bin:$PATH" COUNT="$tmp/count"
check_case() {
  export SCENARIO="$1"
  rm -f "$COUNT"
  local result=0
  bash "$root/ci/verify-android.sh" >"$tmp/output" 2>&1 || result=$?
  [[ "$result" -eq "$2" && "$(cat "$COUNT")" -eq "$3" ]] || {
    cat "$tmp/output"; echo "Unexpected outcome: $SCENARIO"; exit 1;
  }
}
check_case success 0 1
check_case recover 0 2
check_case persistent 6 3
check_case compile 9 1
check_case other 7 1
echo 'PASS: five bounded retry policy scenarios'
