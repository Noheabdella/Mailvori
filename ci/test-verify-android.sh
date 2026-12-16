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
  recover|task429|pom429|summary429) if [[ "$n" -gt 1 ]]; then exit 0; fi ;;
  other) echo 'Unrelated failure'; exit 7 ;;
  compile) echo 'e: file:///src/Main.kt:1:1 Unresolved reference' ;;
  lint) echo 'Lint found 1 errors' ;;
  tests) echo '10 tests completed, 1 failed' ;;
  multi) echo 'FAILURE: Build completed with 2 failures.' ;;
esac
if [[ "$SCENARIO" == task429 || "$SCENARIO" == compile ]]; then echo '> Task :app:compileDebugKotlin FAILED'; fi
printf '\nFAILURE: Build failed with an exception.\n\n* What went wrong:\n'
if [[ "$SCENARIO" == task429 || "$SCENARIO" == compile ]]; then
    echo "Execution failed for task ':app:compileDebugKotlin'."
else
    echo "A problem occurred configuring root project 'Mailvori'."
fi
cat <<'CAUSE'
> Could not resolve all artifacts for configuration 'classpath'.
   > Could not resolve org.example:fixture:1.0.
     Required by:
         root project :
      > Could not get resource 'https://example.invalid/fixture.pom'.
         > Could not GET 'https://example.invalid/fixture.pom'. Received status code 429 from server: Too Many Requests
CAUSE
case "$SCENARIO" in
  pom429|summary429)
    cat <<'POM'
   > Could not resolve org.example:plugin:1.0.
     Required by:
         root project : > org.example:plugin:1.0
      > Could not resolve org.example:plugin:1.0.
         > Could not parse POM https://example.invalid/plugin.pom
            > Could not resolve org.example:bom:1.0.
               > Could not resolve org.example:bom:1.0.
                  > Could not get resource 'https://example.invalid/bom.pom'.
                     > Could not GET 'https://example.invalid/bom.pom'. Received status code 429 from server: Too Many Requests
POM
    if [[ "$SCENARIO" == summary429 ]]; then echo '> There are 26 more failures with identical causes.'; fi ;;
  badpom) printf "   > Could not resolve org.example:other:1.0.\n      > Could not parse POM https://example.invalid/other.pom\n" ;;
  badsummary) printf '> There are 26 more failures with identical causes.\n   > Compilation error. See log for more details\n' ;;
  unknownsummary) printf '   > Could not resolve org.example:unknown:1.0.\n> There are 26 more failures with identical causes.\n' ;;
  mixed) printf "   > Could not resolve org.example:other:1.0.\n      > Could not GET 'https://example.invalid/other.pom'. Received status code 403 from server: Forbidden\n" ;;
  unknown) echo '   > Could not resolve org.example:unknown:1.0.' ;;
  nondep) echo '   > Compilation error. See log for more details' ;;
esac
printf '\n* Try:\n> Run with --stacktrace option to get the stack trace.\n\nBUILD FAILED\n'
exit 6
MOCK
printf '#!/usr/bin/env bash\nprintf "%%s\\n" "$1" >> "$DELAYS"\n' >"$tmp/bin/sleep"
chmod +x "$tmp/bin/gradle" "$tmp/bin/sleep"
export PATH="$tmp/bin:$PATH" COUNT="$tmp/count" DELAYS="$tmp/delays"
check_case() {
  export SCENARIO="$1"
  rm -f "$COUNT" "$DELAYS"
  local result=0
  bash "$root/ci/verify-android.sh" >"$tmp/output" 2>&1 || result=$?
  [[ "$result" -eq "$2" && "$(cat "$COUNT")" -eq "$3" ]] || {
    cat "$tmp/output"; echo "Unexpected outcome: $SCENARIO"; exit 1;
  }
  local expected=""
  if [[ "$3" -gt 1 ]]; then expected=30; fi
  if [[ "$3" -gt 2 ]]; then expected=$'30\n60'; fi
  [[ "$(cat "$DELAYS" 2>/dev/null || true)" == "$expected" ]] || { echo "Unexpected delays: $SCENARIO"; exit 1; }
}
check_case success 0 1
check_case recover 0 2
check_case task429 0 2
check_case persistent 6 3
check_case compile 6 1
check_case lint 6 1
check_case tests 6 1
check_case multi 6 1
check_case mixed 6 1
check_case unknown 6 1
check_case nondep 6 1
check_case other 7 1
check_case pom429 0 2
check_case summary429 0 2
check_case badpom 6 1
check_case badsummary 6 1
check_case unknownsummary 6 1
echo 'PASS: 17 bounded retry policy scenarios' 
