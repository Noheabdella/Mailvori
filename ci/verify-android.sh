#!/usr/bin/env bash
# Retry only a single Gradle failure whose dependency-resolution leaves are HTTP 429.
set -euo pipefail

rate_limited() {
    # A failed task marker is not itself a compiler error. Inspect the cause tree.
    awk '
        /^> Task .* FAILED$/ { if (++failed_tasks > 1) bad=1 }
        /^FAILURE:/ { if (++failures > 1 || $0 != "FAILURE: Build failed with an exception.") bad=1 }
        /^e: |^error:|Exception in thread|Lint found [1-9][0-9]* errors|[0-9]+ tests? completed, [1-9][0-9]* failed/ { bad=1 }
        /^\* What went wrong:$/ { if (++sections > 1) bad=1; active=1; next }
        /^\* / { active=0 }
        # Gradle may collapse repeated causes at the end of a dependency tree.
        # Accept only the exact terminal summary after a fully classified 429 leaf.
        active && /^> There (is 1 more failure|are [1-9][0-9]* more failures) with identical causes\.$/ {
            if (summary || !leaf429 || !hits) bad=1
            summary=1; next
        }
        active && /^[[:space:]]*> / {
            if (summary) bad=1
            required=0
            match($0, /[^ ]/); depth=RSTART
            cause=substr($0,depth+2)
            if (seen && ((depth <= previous && !leaf429) || (depth > previous && leaf429))) bad=1
            seen=1; previous=depth; leaf429=0
            if (cause ~ /^Could not (GET|HEAD) / && cause ~ /Received status code 429 from server: Too Many Requests$/) { leaf429=1; hits++ }
            else if (cause !~ /^Could not (resolve |resolve all |download |get resource |find )/ && cause !~ /^Could not (GET|HEAD) / && cause !~ /^Could not parse POM https:\/\/[^[:space:]]+$/) bad=1
            # Missing artifacts and non-429 HTTP failures are not transient 429s.
            if (cause ~ /^Could not find / || (cause ~ /^Could not (GET|HEAD) / && !leaf429)) bad=1
            next
        }
        active && /^Execution failed for task / { if (++roots > 1) bad=1; next }
        active && /^A problem occurred configuring (root )?project / { if (++roots > 1) bad=1; next }
        active && /^[[:space:]]*Required by:$/ { required=1; next }
        active && required && /^[[:space:]]+(root project|project) / { next }
        active && /^[[:space:]]*$/ { next }
        active { bad=1 }
        END { exit !(failures==1 && sections==1 && roots==1 && hits>0 && leaf429 && !bad) }
    ' "$1"
}

log="$(mktemp)"
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
    result=0
    gradle --console=plain --no-daemon :core:model:check :app:assembleDebug :app:lintDebug :app:testDebugUnitTest >"$log" 2>&1 || result=$?
    cat "$log"
    if [[ "$result" -eq 0 ]]; then
        exit 0
    fi
    if [[ "$attempt" -eq 3 ]] || ! rate_limited "$log"; then
        exit "$result"
    fi
    delay=$((attempt * 30))
    echo "Dependency resolution was rate-limited; bounded retry $attempt of 2 after ${delay}s."
    sleep "$delay"
done
exit 1
