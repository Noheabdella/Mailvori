# Roadmap
- Phase 1: build and validate Compose scaffold, add lifecycle-safe state, persistent encrypted database and tests.
- Phase 2: provider contracts and mock sync, then Gmail OAuth, Microsoft Graph, and IMAP/SMTP (including corporate servers and VPN configurations). Validate each provider separately; legacy Exchange is not guaranteed.
- Phase 3: categories, saved account groups, manual classification, rules, smart folders, advanced search and sorting.
- Phase 4: encrypted offline mail and attachments, durable drafts, per-account sync, outbox, conflict handling and uncertain-delivery reconciliation. Default 30 days and 1 GB, adjustable; keep-offline option.
- Phase 5: safe MIME/HTML rendering, tracking protection, suspicious link warnings, attachment handling, optional biometrics and optional OpenPGP with signing and key management. Security baseline applies from Phase 1.
- Phase 6: templates, signatures, snooze, scheduled send, undo send, notifications, accessibility, themes and configurable gestures.
- Phase 7: integration, performance, security and usability tests, dependency/license review, reproducible builds and signed release. GitHub Releases and potential F-Droid distribution.
