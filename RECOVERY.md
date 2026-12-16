# Recovery tracker

Observed 2026-12-16 during the implementation session. This is a dated snapshot, not a continuously updated service. Recheck before acting.

- Main: `85fc02d74b4ae03f023060be5345b2a20b559dbd`; protected.
- PR #16: head `39710dd07a76cf08b1a103ce513a3f7bdca5afa2`; classifier and mock regression changes committed. 12 local scenarios passed. [Exact-head Android CI](https://github.com/Noheabdella/Mailvori/actions/runs/49791242874) queued at observation; review unresolved. Do not merge until all gates pass.
- PR #14: head `ecc7ba362468bee47dd210f08cd042bef1711b68`; last known CI failure was Maven 429. Verify current state, then address secure vault and Android runtime evidence.
- PR #15: head `7d5b4e081e45611fdb8d5e4df96ac6930088b535`; last known review finding: rotation can lose submission outcome. Preserve uncertainty and prevent duplicate sends. Test activity recreation and process death.

Next: obtain exact-head CI and review for #16; independent work on #14/#15 where possible. No functional alpha or release claimed. Update with actual SHA, evidence, blockers, and next task after each implementation session.
