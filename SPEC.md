# MAILVORI
## Master product and engineering specification
**Version 1.2 — Owner-approved for implementation | 16 December 2026**

**Mission:** Give people a free, private and reliable way to manage email on Android, regardless of their provider, while retaining control of their own data.

### Executive decision
Build a native Android, local-first universal email client. Mailvori must never require its own cloud, subscription, advertising, tracking service or remote account. The user owns their local data, chooses how it is stored and can take it elsewhere. Reliability and privacy take priority over adding features or meeting arbitrary deadlines.

### How to read this specification
- **CONFIRMED:** A decision established in the owner interview or previously agreed project requirements.
- **PROPOSED:** A recommended engineering default inferred from the owner's principles; becomes the operating baseline upon approval of this document.
- **RESERVED:** A future decision that still needs explicit owner approval, legal review, access or independent verification. Approval of this document does not grant it automatically.

### Contents
1. Product constitution and boundaries
2. Functional requirements and user experience
3. Privacy, security and user freedom
4. Architecture, data and performance
5. Quality standards and acceptance tests
6. Engineering workflow and authority
7. Recovery plan and release gates
8. Reporting, incident management and approval

### Approval sought
Approve this document as the controlling specification for routine engineering. It supersedes contradictory informal instructions and replaces unsupported deadline promises with evidence-based gates. It does not itself authorize publication, licensing changes, spending, or weakening protections. This revision incorporates the useful portions of the supplied specification review, corrects conflicting recommendations, and retains the existing product constitution. No repository or automation changes are made by preparing this document.

---

# 1. Product constitution and boundaries

### Confirmed non-negotiable principles
- Freedom: multiple providers, multiple accounts, user-managed settings, local import/export, no lock-in. Users decide where their email is hosted and how much is cached.
- Privacy: no Mailvori-controlled service, telemetry, tracking, advertising, remote crash reporting or hidden network activity. No mandatory Mailvori registration.
- Reliability: no silent data loss, concealed failures, or automatic resend after uncertain submission. Preserve work and recover safely from interruptions.
- Free access: every Mailvori feature is free. No ads, subscription, paywall, paid tier or hidden fee. Existing provider, device and internet costs remain outside Mailvori's control.
- Local-first: the app connects directly to user-selected providers. No Mailvori-owned push relay, sync proxy, cloud backup, remote configuration or analytics SDK. User-initiated exports remain under user control; no automatic external upload.

### Audience and scope (proposed defaults)
Design for ordinary email users, power users, privacy-conscious individuals and people managing several personal/work accounts. Prioritize Android 10+ phones and tablets. Do not create iOS, web, desktop clients, hosted services or an AI assistant under this specification. No mandatory external service for categorization or search. Features that need a backend must use a local alternative or be explicitly deferred.

### Source availability and redistribution
CONFIRMED: the owner wants people to inspect, modify and distribute Mailvori only if it remains free of charges, hidden monetization and monitoring. PROPOSED: use the description “source-available, free-of-charge email client” until counsel reviews the license. Under the Open Source Definition, restrictions on selling copies conflict with free redistribution; this is not a conventional OSI-approved open-source licensing model. Do not claim otherwise. Reference: Open Source Initiative, The Open Source Definition, https://opensource.org/osd (accessed 15 Dec 2026).

PROPOSED: prepare a nonbinding license requirements brief (`docs/LICENSE_CHOICE.md`) for legal counsel. Permit personal and business use, modification and free redistribution, while prohibiting paid distribution, monetized features, advertising and hidden monitoring. Do not adopt a time-limited source-available license that later permits conduct contrary to these requirements, or a noncommercial-use restriction that prevents ordinary business users from using Mailvori. Do not install an ambiguous draft as the effective `LICENSE` file.

RESERVED: legal counsel must draft/review the exact terms, downstream obligations, attribution, existing contribution rights, dependency compatibility and enforceability. Owner approves any license change. Do not relicense existing third-party code or imply the license can technically prevent all abusive forks. No donations or other monetization under this baseline unless separately approved.

---

# 2. Functional requirements and user experience

### Account and provider support
CONFIRMED: support standards-compatible providers with manual configuration and simplified setup for Gmail, Outlook/Microsoft, Yahoo, iCloud and custom business servers. PROPOSED: deliver generic IMAP/SMTP first, then provider-specific authentication and configuration. Prefer direct OAuth where supported, PKCE for native public clients, provider-issued app passwords where permitted, and explicit server/port/TLS settings. No bundled confidential client secret, password proxy or claim that every server works. Maintain `docs/PROVIDER_MATRIX.md` as a living compatibility matrix with provider, supported protocol, authentication method, verified endpoint/port/TLS configuration, OAuth scopes and consent requirements where applicable, app-password eligibility, test date/environment, exact commit and known limitations. Verify provider documentation before filling settings; do not infer app-password availability or promise untested compatibility. Initial rows: generic IMAP/SMTP, Gmail, Outlook/Microsoft, Yahoo, iCloud and custom business servers. Until tested, mark each workflow unverified. Developer registration may be necessary for direct OAuth but must not introduce a Mailvori-hosted backend or compulsory paid service. POP3 and proprietary enterprise protocols beyond the tested set are not required for alpha; assess demand before adding them.

### Core workflows (required for stable release)
- Add, validate, switch, group and remove accounts; all-accounts and per-account inboxes; explicit account identity in messages and compose.
- Receive, read, send, reply, reply-all and forward; drafts, recipients, attachments, signatures, folders, archive, delete, move, star, mark read/unread, and refresh. Keep server actions distinct from local-only labels.
- Search locally across selected accounts; sort/filter by date, sender, unread, star and attachments. Gmail-like default categories; customizable categories, rules and account groups. No cloud classification.
- Offline reading and compose: choose full mailbox including attachments, recent history, or storage budget. Explain what is cached; allow per-account sync windows, attachment auto-download and manual refresh.
- Durable drafts and outbox; sync on reconnect where safe. Track queued, sending, accepted, failed and uncertain states. Server acceptance is not proof of recipient delivery. Reconcile before any explicit resend of uncertain mail.
- Local backup/restore, import/export and account removal; user-selectable standard formats such as EML/MBOX, encrypted backup by default. Clearly warn before unencrypted export.

### UX and accessibility
CONFIRMED: familiar, simple interface with advanced controls available rather than forced on everyone. PROPOSED: clean inbox, readable typography, dark/light/system themes, visible sync/error state, accessible labels, keyboard and TalkBack support, scalable text, 48dp minimum touch targets where practical, confirmation for destructive actions and undo when safe. Keep sensitive notification previews hidden by default with opt-in detail. Local notifications only; communicate background scheduling and provider limitations. No dark patterns, artificial restrictions, misleading success messages or destructive defaults.

---

# 3. Privacy, security and user freedom

### Data protection (confirmed)
Encrypt emails, credentials, attachments, drafts and other sensitive account data at rest by default, including search indexes and cached files. Store keys in Android Keystore and use authenticated encryption and a maintained encrypted database. App PIN/biometrics are optional; avoid misleading claims that an app lock alone provides encryption. Disable Android automatic backup of sensitive data; local encrypted exports use independent password-derived keys with a reviewed KDF. Never log mail, tokens, passwords, private headers or backup keys. Redact diagnostics and allow users to manually share them. Minimize permissions; request only when needed. No trackers or remote diagnostics.

### Transport: proposed implementation of the owner's exception policy
The owner confirmed that users must be warned about insecure connections but retain freedom to use them. Default to verified TLS (TLS 1.2+), hostname validation and mandatory STARTTLS where configured; never fall back silently. Offer explicit custom CA/certificate trust scoped to a server/account, with fingerprint verification and warnings for certificate changes.

For genuinely legacy servers, permit an intentionally selected, separately labeled insecure mode only after clear risk disclosure, explicit account-specific consent and a persistent visible warning. Show the exact server/port and whether credentials/content can be exposed. Do not use real accounts for development tests. No global trust-all switch, automatic fallback, hidden exceptions or cross-account reuse. Revoke consent when server/security settings change and provide immediate disable/reset. Prefer custom trust and secure server repair. The proposed legacy-mode design is a distinct approval item; current strict TLS behavior remains until approved, threat-modeled and tested. A bypass, unannounced downgrade or insecure default is always release-blocking.

Maintain `docs/THREAT_MODEL_LEGACY_MODE.md` before implementing exceptions. Separately identify valid TLS, explicitly trusted private CA/certificate, account-scoped certificate exceptions and intentionally unencrypted legacy transport. Threat-model interception, credential theft, impersonation and downgrade; do not suggest certificate pinning can protect plaintext transport. Require deliberate consent, prominent persistent account warnings, re-authentication where appropriate, exact endpoint scoping, revocation on configuration or certificate changes, and redacted local audit events. Develop behind a disabled-by-default feature flag with disposable fixtures; do not enable in a distribution build until the owner-approved policy and negative tests pass. Never trust all certificates globally.

### Threat model and required controls (proposed)
Protect against device theft, cross-account access, hostile messages/attachments, malicious links, certificate impersonation, token theft, tampering, unintended network activity and duplicate delivery. Render safe text by default; sanitize HTML, block remote images/tracking pixels and active content, do not load external resources without explicit user action. Open links externally after warning where appropriate; sanitize attachment paths and use scoped storage. No executing attachments. Keep PGP optional; never imply all email is end-to-end encrypted. Verify keys, warn on missing/mismatched keys, and prevent silent encryption downgrade.

Deletion: support local removal, key deletion and separate explicit provider-side deletion. Do not promise physical overwrite of flash or copies held by providers/recipients. Security exceptions do not waive encryption at rest, account isolation, or other release gates.

---

# 4. Architecture, data and performance

### Preserve the existing direction
PROPOSED: retain Kotlin, Jetpack Compose, Android 10+ (API 29), modular Android app and core model; current repository Noheabdella/Mailvori. Keep the existing maintained Jakarta Mail/Angus transport unless a concrete incompatibility requires replacement. Use a local repository/data layer with encrypted Room-compatible storage (preferred candidate: maintained SQLCipher Community Android integration, subject to dependency/license review, device benchmarks and owner approval of any major architecture change), direct Android Keystore for per-account secrets, and WorkManager or appropriate Android scheduling for safe background sync. No major architecture change without owner approval.

### Storage decision record
Use an ADR to compare maintained encrypted database options against full at-rest protection (including database indexes and auxiliary files), Android compatibility, key management, migrations, backup and recovery, performance, licensing and dependency security. Evaluate Room + SQLCipher Community first; pair it with platform AES-GCM/Keystore-protected keys for credentials and encrypted attachments. Do not treat encrypted preferences/files beside a plaintext Room database as full database encryption. Do not add deprecated security abstractions or a cloud-dependent database service. Record the selected version, obligations, benchmarks and approved migration design before adoption. Never use a real mailbox for the storage evaluation.

### Data and concurrency design
- Every account, message, folder, attachment, rule, draft and operation carries a stable account identity. Scope queries and mutations to it. IMAP identities include mailbox UIDVALIDITY and UID; reject stale identities and refresh safely.
- Serialize conflicting writes per account; perform network/database work off the UI thread. Preserve in-flight submission state across rotation; persist minimal encrypted delivery metadata for process death. Never blindly retry a submission whose acceptance is unknown.
- Local encrypted database is the UI's durable source of truth. Sync incremental changes with checkpoints; handle remote deletions, conflicts, token expiry, slow servers and storage pressure. Use transactions and idempotent local operations. Keep accounts isolated during import and restore.
- Database schema versioning, tested migrations and recoverable backups; no destructive migration fallback. On failure stop, retain data, explain recovery and never silently reset storage.
- Avoid large allocations: bounded paging, streaming attachments, limits on decompression and parsing. Local cleanup honors retention policies and protects drafts/outbox. Data is user-removable; no hidden cache.

### Proposed measurable performance budgets
These are initial engineering targets, not measured results. Benchmark a representative Android 10+ low-end device (3 GB RAM, or closest available documented reference), plus current Android and a midrange device. Publish method and results; seek owner approval for material relaxation. Add a Gradle macrobenchmark/test harness using the actual application ID and representative release-like builds. Record cold-launch median/p95, 10k-header search, cached message opening, storage limits and network/battery behavior. Attach machine-readable results and methodology to CI or the daily report. Emulator performance is diagnostic only; reference physical-device measurements are required for final acceptance. Keep long battery tests separate from fast PR checks.
| Metric | Acceptance target |
|---|---|
| Cold launch | Median ≤3 s; p95 ≤5 s, 20 runs |
| Cached inbox/search | p95 ≤1 s for first visible results with 10,000 headers |
| Cached message opening | p95 ≤500 ms for ordinary plain-text mail |
| Stability | No crashes/ANRs in mandatory journeys and stress tests |
| Idle battery | ≤3 percentage points incremental drain over matched 24 h baseline, documented 30-min sync setting |
| Storage/network | Honor selected limits; no silent eviction of unsent work; safe recovery under throttling and intermittent connectivity |

---

# 5. Quality standards and acceptance tests

### Definition of done (confirmed)
A feature is complete only when implemented without placeholders, integrated, documented, secure, accessible, tested under normal and unexpected conditions, regression-safe and approved. Code, commit count, successful compilation and simulated UI alone do not establish complete functionality. Evidence must identify exact commit, test environment, result and known limitations.

### DONE MEANS — final handoff checklist
- [ ] Matches the brief: all requested deliverables and acceptance criteria are satisfied.
- [ ] Built from the approved toolbox template, where applicable; any necessary deviation is documented.
- [ ] Every number double-checked: calculations, counts, dates, measurements, versions and claims trace back to evidence.
- [ ] Required tests, security checks and reviews passed; missing or failed checks are explicitly marked, not treated as success.
- [ ] Ready to send as is: complete, clear, usable, correctly formatted, with working links and no placeholders or exposed secrets.
- [ ] Required sign-offs recorded; exact approved version and evidence registered in the toolbox when applicable.

All six applicable checks must pass before declaring the result DONE. Mark genuinely inapplicable checks N/A with a reason. Any failed or unverified mandatory check blocks completion. This checklist supplements, never replaces, feature-specific acceptance and release gates.

### Proposed mandatory acceptance matrix
| Gate | Required evidence |
|---|---|
| Provider auth | Disposable-account connect, invalid/expired secret, refresh/revoke, logout and reconfigure; provider matrix. |
| Mail reception | Authenticated IMAP on Android, list/read/folders, UID changes, malformed MIME, attachments and no unintended read-state changes. |
| Submission | Android send/reply/forward to controlled recipient; receipt verified; network loss before/after acceptance, restart and rotation; no blind retry. |
| Security | Valid, untrusted and wrong-host certs; missing STARTTLS; approved opt-in exceptions scoped and warned; credential tampering, wrong keys and account substitution. |
| Persistence | Restart, process death, encrypted storage and Keystore runtime; migrations, backup/restore, deletion and disk-full recovery. |
| Account isolation | Duplicate provider IDs, search, attachments, drafts, rules, outbox and removal never expose another account. |
| Offline/reconnect | Cached mailbox/attachments, drafts retained, queue recovery, sync checkpoints and no duplicate send. |
| Usability | TalkBack, font scaling, dark mode, rotation, small screen, permission denial and error clarity. |
| Privacy | Inspect packaged manifest and network destinations; no trackers/hidden services, secret leakage, plaintext sensitive files or backup leaks. |
| Performance | Reproducible reference-device results against Section 4 budgets. |

### Reproducible test infrastructure
Maintain `docs/TESTING.md` and isolated fixtures under `test-fixtures/`. Use pinned, reviewed fixture dependencies or container image digests, loopback/private test networking, restricted external egress, disposable accounts, generated test certificates, bounded timeouts and automatic cleanup. No real mailbox data or committed real credentials. Prefer existing loopback tests before introducing a larger test stack. Test Android authenticated IMAP list/read and SMTP submission with receipt verification, valid/invalid TLS, wrong host, missing STARTTLS, account isolation, malformed mail, rotation, process death, interrupted sends and storage failure. Record separately JVM, emulator and physical-device evidence. External provider checks require legitimate authorized disposable accounts and verified provider policies; do not assume bulk consumer-account provisioning or free developer tenants are available. Keep provider secrets out of PR workflows and logs.

### Release-blocking defects (confirmed)
Data loss or corruption, credential exposure, unauthorized access, duplicate or concealed failed submissions, unexplained crashes in core workflows, undisclosed monitoring/network activity, failed mandatory checks, and unresolved critical/high security risks block release. Missing mandatory tests count as not passed. Do not suppress checks to meet a deadline. Correct the underlying defect, add regression coverage, rerun the affected and full required suite. A knowingly enabled legacy connection is not a hidden downgrade; any unintended exposure outside its explicit scope is a blocker.

---

# 6. Engineering workflow and authority

### Roles and sign-off (confirmed; execution method proposed)
| Role | Accountability and sign-off |
|---|---|
| Owner | Product requirements, major architecture/scope/security/privacy changes, licensing, spending/access, final acceptance and public publishing. |
| Development | Implement scoped change, preflight, tests, docs and functional evidence. |
| Security | Review threat model, data boundaries, dependencies, secret scan, code/manifest and risks. |
| QA | Reproduce acceptance workflows on suitable environments and record results; verify regression and negative cases. |
| Senior reviewer | Separate oversight, audit evidence, approve integration only when gates pass; halt release if not. |

AI roles may be sequential review perspectives; do not represent them as independent employees, human penetration testers or continuously running agents. Record actual reviewer identity and tool access. Maintain `docs/AI_REVIEW_PERSONAS.md` and review templates for development correctness, security, architecture when relevant, and QA; record exact commit, reviewer/model or tool where known, timestamp, scope, evidence, limitations, unresolved findings and decision. Attach records to PRs without secrets. Use separate review passes or sessions where available; do not invent signed attestations or claim independence not established by evidence. Routine merges do not require the owner to act as a human senior reviewer; keep existing branch protections and genuine required reviews intact. Before production obtain independent human security review and owner acceptance. If a required sign-off is unavailable, mark it pending, not approved.

### Standard execution cycle (proposed)
1. Inspect main, open PRs, review findings and exact-head CI; select highest-priority unblocked issue. Define acceptance criteria and dependencies in a durable issue.
2. Work in a dedicated checked-out repository with Android SDK, Gradle/JDK and emulator. Create a scoped branch; preserve agreed architecture. Run targeted checks locally before PR when available, otherwise disclose CI-only verification.
3. Implement smallest complete increment plus positive/negative tests. Review privacy, concurrency and data integrity. Commit traceable changes; document scope and known gaps.
4. Open/update PR. Require secret scan, compile, lint, tests, applicable emulator/runtime tests and review. Fix causes, not symptoms. No check suppression or protection bypass. Verify exact head and current base, resolve review findings with evidence, then squash merge under protected rules.
5. Verify integrated main, capture artifact/evidence, close only accepted issues. Revert a harmful code change through reviewed PR; never destructively roll back user data. Continue the next unblocked task.

Routine fixes and refactoring are delegated. Owner approval is required for big architecture changes, major technology replacements, requirement deviations, significant privacy/security changes, new sensitive permissions, paid services, licensing and public releases. No blocker may stop unrelated safe work. If authorization is required, state exact intervention; never fabricate work or repeatedly restart a broken automation. Provisioning a persistent coding environment requires actual available access; do not claim it exists until verified.

---

# 7. Recovery plan and release gates

### Immediate queue (historical baseline, last inspected 15 Dec 2026; not a fresh audit)
Main 85fc02d7: PR #13 transport merged; CI #19 passed. SMTP loopback acceptance and TLS negatives passed on JVM, not live Android send/receive. Senior review: 50/100; development automation paused and requiring intervention. PR #14 failed CI #20 on Maven Central HTTP 429; PR #15 CI #22 passed but rotation can lose submission outcome; PR #16 CI #23 passed but retry classifier misidentifies dependency task failures. All three remained unmerged at that inspection. Recheck current state before edits. Move ongoing status out of this specification into a living `RECOVERY.md` or equivalent issue tracker, recording timestamp, main SHA, exact-head CI links, open review findings, blockers, ownership, completed verified work and next unblocked action. Update it after each implementation session; never copy stale example statuses as facts.

### Recovery sequence (proposed)
1. Fix retry classification using realistic dependency-resolution fixtures and bounded backoff; keep genuine compiler, lint, test and security failures fatal. Evaluate trusted dependency caching without weakening supply-chain checks. Resolve PR #16 review, verify CI and merge when approved.
2. Rebase/update vault PR #14 against current main, run exact-head checks; verify Android Keystore persistence, tampering, deletion and isolation. Resolve findings and integrate. Do not claim encryption based on source alone.
3. Fix PR #15 lifecycle-owned submission state and durable encrypted outcome reconciliation as scope permits. Test rotation and process death during send; integrate credential vault, account configuration and live interface. Verify actual Android IMAP/SMTP in disposable controlled fixtures; prove receipt. Keep test and demo data separate.
4. Complete core provider workflows, offline storage/outbox, portability, security and accessibility in priority order. Add required positive and negative tests; no optional enhancements until core gates are met.

### Supporting work and sequencing
Start the recovery tracker, provider matrix and issue-to-gate mapping immediately alongside stabilization. Build controlled protocol fixtures as part of the functional alpha, then encrypted persistence and offline recovery; complete benchmark harness and broader security/usability coverage before stable release. License preparation may run in parallel, but final terms require legal review and owner approval before public distribution. Legacy connection exceptions require their separate threat model and gates; do not use them to make secure alpha testing pass.

### Stage exit criteria
| Stage | Required exit criteria |
|---|---|
| Private alpha | Manual secure IMAP/SMTP; disposable account configuration, read/send/reply; secure credential handling; safe delivery states; actual Android integration evidence; passed CI; documented limitations. |
| Private beta | Advertised provider setups tested; multiple accounts; encrypted mailbox/drafts/outbox; offline/restart/reconnect, attachments, backup/restore; mandatory feature and security regressions. |
| Stable public | All agreed mandatory workflows and provider claims verified; no release blockers; performance/accessibility; independent human security review, approved license, privacy docs, signed reproducible/verifiable release where feasible; owner acceptance and explicit publishing approval. |

Every candidate includes exact SHA/version, APK link and raw SHA-256, test report, install/upgrade/remove instructions, dependency SBOM and known limitations. Test with disposable accounts until ready. No public release or production signing without explicit approval. A green prototype is not a functional alpha.

---

# 8. Reporting, incidents and owner approval

### Priorities and daily reporting (confirmed)
Security/privacy vulnerabilities → data loss/reliability defects → broken core workflows → performance → missing required features → UX → optional enhancements. Severity overrides cosmetic preferences. Deliver one consolidated daily report with current main SHA, merged work, tests passed/failed/skipped, blockers, fixes and next unblocked task. Escalate critical security issues or required owner intervention immediately when execution is available. Keep sensitive evidence redacted. Do not imply continuous work between sessions; scheduled reviewer is oversight only.

### Incident and KPI policy (confirmed intent; proposed metrics)
Maintain a durable incident log: issue ID, symptom, impact, exact reproduction, root cause, corrective commit, regression test, prevention, responsible role and verification. For repeated failures, change the process rather than merely retry. Escalate with safe alternatives and record why a gate is blocked. Report 100% required checks before merge, ≥90% first-attempt CI success (rolling 30 completed non-cancelled runs; state sample size), zero known high/critical unresolved risks, zero false completion claims, zero unapproved bypasses. Report unknowns explicitly. Senior score: delivery 30, testing 25, security 25, accountability 20; target ≥95, but any missing release gate overrides score. Review the daily schedule and change it only after approval; don't promise immediate alerts without an available execution path.

Automate KPI measurement from the actual Android CI workflow and run-attempt metadata using least-privilege read-only access. Count the first attempt outcome per run (including a failed first attempt later rerun successfully), exclude cancelled runs as defined, state denominator and time window, and report insufficient history explicitly. Keep the 90% rolling target an engineering improvement signal, not a merge gate that prevents fixes. No unpinned third-party actions, privileged workflow execution of PR-controlled code or unnecessary repository-write permissions. Publish aggregate evidence in the daily report or a small artifact.

### Owner approval record
The following proposed defaults resolve the remaining interview questions; they are not claimed as earlier owner confirmations.
- A. Retain Android 10+ and adopt the measurable performance budgets and acceptance matrix in Sections 4–5.
- B. Adopt the scoped, deliberately enabled legacy-connection exception policy in Section 3, after threat model and tests. Strict TLS stays the default. No blanket trust bypass.
- C. Adopt the staged release gates, delegated workflow, reporting cadence, KPI definitions and recovery sequence.
- D. Use source-available terminology and obtain legal review of free-only/no-monitoring redistribution terms. Exact license remains reserved for a separate approval.
- E. Retain user control, no fees/cloud/monitoring, no release blockers and owner approval for major changes. No new backend or paid service.
- F. Adopt the additional provider matrix, test infrastructure, review evidence, recovery tracker, KPI measurement, benchmark harness and version control requirements in v1.1. Evaluate SQLCipher Community as the preferred encrypted database candidate; this is not approval to migrate architecture or adopt a license. The custom license requirements brief and legacy-mode threat model may be prepared; publication of legal terms and activation of insecure modes remain gated.

- G. Adopt the DONE MEANS final handoff checklist in Section 5.

**Decision:** Approved for implementation by the project owner on 16 December 2026 in conversation. All previously reserved decisions remain gated. Repository integration is pending review; do not tag this baseline as integrated until merged. No release, licensing or security exception activation is authorized by this approval.

Upon approval, use this specification as the implementation baseline. Store the controlling Markdown as `SPEC.md` in the repository through a reviewed PR, use versions `vMAJOR.MINOR-draft`, `vMAJOR.MINOR-approved`, and `vMAJOR.MINOR-superseded`, and record owner approval and the exact approved commit; create `spec/v1.2-approved` only after actual approval and integration. Record approved changes in a changelog, map issues and reusable issue templates to the acceptance gates in Section 5, and align `REVIEWER_INSTRUCTIONS.md` and scheduled reviewer instructions. Do not create a competing specification or treat a draft as approved. Approval of this document does not approve any unverified APK or waive any required review. No repository or automation was modified in preparing it.


## Revision record — v1.1

Source: owner-supplied *Mailvori — Specification Review Recommendations* (16 December 2026), items 1–10, evaluated against the owner interview and v1.0. Accepted: provider matrix, legacy threat model, encrypted-storage ADR and benchmarks, test fixtures, evidence-based review roles, living tracker, KPI measurement and versioned baseline. Rejected or replaced: off-the-shelf license recommendations that conflict with free-use terms; plaintext database combined with separately encrypted files as the storage solution; unpinned/open test stack and unsupported account provisioning assumptions; mandatory human review for every routine merge; KPI-based obstruction of corrective work; unverified example provider settings and stale example PR status.

This revision preserves all confirmed product requirements. Remaining reserved decisions include exact legal terms, major architecture adoption, approval and activation of legacy connection policy, sensitive access/spending, independent review, signing and public release.


## Revision record — v1.2

Added the owner-requested DONE MEANS checklist; supplemented the four supplied criteria with mandatory verification and traceable sign-off. All existing requirements and approval gates remain unchanged.
