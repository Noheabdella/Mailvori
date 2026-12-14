#!/usr/bin/env bash
# Retry only an explicitly recognized dependency-resolution HTTP 429.
# A compiler, lint, test, security, or other failure is never retried here.
set -euo pipefail

log="$(mktemp)"
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
    result=0
    gradle --no-daemon :core:model:check :app:assembleDebug :app:lintDebug :app:testDebugUnitTest >"$log" 2>&1 || result=$?
    cat "$log"
    if [[ "$result" -eq 0 ]]; then
        exit 0
    fi
    if [[ "$attempt" -eq 3 ]] || ! grep -Fq 'Received status code 429 from server: Too Many Requests' "$log" ||
        ! grep -Eq 'Could not resolve|Could not GET' "$log" ||
        grep -Eq '^> Task .* FAILED|Exception in thread|Lint found [1-9][0-9]* errors|^e: file:' "$log"; then
        exit "$result"
    fi
    delay=$((attempt * 30))
    echo "Dependency resolution was rate-limited; bounded retry $attempt of 2 after ${delay}s."
    sleep "$delay"
done
exit 1
