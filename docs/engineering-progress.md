# Engineering progress

## 2026-12-04 — CI secret scanning

- Verified baseline: main commit cc4fbbb56914a279e1d68137a4f91332e90462a5, [Android CI #2](https://github.com/Noheabdella/Mailvori/actions/runs/47301484949), completed successfully, debug artifact uploaded. This is not a security assessment.
- Candidate change: 6b1a7a8029ddc4cad9984da2f599359316566cc0. Gitleaks 8.30.1, MIT, pinned to the upstream Linux amd64 image digest ([package](https://github.com/gitleaks/gitleaks/pkgs/container/gitleaks)). Scan all locally reachable history and checked-out files before build. Run scanner offline with read-only mount and dropped capabilities. Redact findings and use nonzero exit status to block builds. Verify both clean input and an invented nonfunctional token fixture via stdin.
- Evidence for candidate: CI pending; no successful security scan claimed. Review scanner logs, check default config/ignore policy and false positives, and verify PR checks before merge. A repository contributor could modify the workflow or ignore rules; enforce required reviews and protected CI configuration at repository level before production. Branch protection settings not verified.
- Next: dependency vulnerability gate, SBOM, and APK permission/manifest checks; then encrypted persistence. No production releases or external services authorized. No real mailbox data allowed.
- Automation: earlier scheduled iterations made no commits. Every future cycle must start from current GitHub state, prefer advancing an existing PR, and report exact evidence or a concrete tool error.

## 2026-12-04 — APK permission gate

- PR #1 merged as 0abd8ec80c0a02e17cbfd24c619a7993c46bb168; [main CI #4](https://github.com/Noheabdella/Mailvori/actions/runs/47341117110) passed. Ruleset 28748022 protects main; zero independent approvals during development by maintainer decision. No independent review claimed.
- Candidate adds fail-closed aapt2 permission output allowlist, synthetic negative tests and SHA-256 sidecar for debug APK. AndroidX internal permission is allowed by name; protection-level and exported component verification remain separate follow-up work. No network permission authorized yet. CI evidence pending; do not claim tests passed until verified.
- Next: verify candidate CI, then manifest security attributes and dependency vulnerability scanning/SBOM.
