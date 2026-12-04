# Architecture decisions
Native Kotlin/Compose, modular offline-first client. Core model has no Android dependencies. Add database, crypto, provider adapters, sync, and feature modules as implementation requires, avoiding empty abstractions. Use encrypted Room/SQLCipher storage and Keystore-wrapped keys; provider OAuth or approved server authentication; persistent per-account sync using WorkManager. Validate library versions and interoperability before use.

Account IDs are scoped identities; provider message IDs alone are not unique. Use account-scoped foreign keys and repository operations. Groups and categories affect views, not security boundaries. All accounts includes all connections; Personal and Work are optional default groups, overlapping custom groups are allowed, and individual selections are independent. Preserve originating account on replies. Corporate policy overrides local preferences where enforceable. No centralized email store or mandatory backend.

OpenPGP is optional and requires verified recipient keys, lifecycle management, PGP/MIME and no downgrade. Do not persist decrypted content by default. HTML rendering must block scripts, unsafe navigation and remote resources. Offline queued sends require durable state, reconciliation and explicit uncertain status; exact scheduled send is not guaranteed. Use resource limits, encrypted backups, private notifications and no default telemetry.

This is a planned architecture; the current scaffold has only in-memory sample data and a pure Kotlin query model.
