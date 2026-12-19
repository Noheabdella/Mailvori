# Mailvori UI rebuild acceptance — development candidate
Owner test: 18 December 2026. Recording showed a sparse inbox, tiny text-only actions, a reader with only Reply, a composer with no Send, and an account setup route that was hidden under "Live mail test". The screen becomes black when entering the live route; the existing FLAG_SECURE is intentional and retained.
 
This candidate is an original Material 3 mail-client UI, not a copy of a specific proprietary app. The teal/slate palette, drawer ordering and sample layout are implementation decisions for owner review.
 
## Candidate scope
- Demo inbox with compact sender avatars, read/unread, account identity, category tabs, search, star and filtering.
- Drawer with folders, selected accounts, add/manage account, categories and appearance. Demo folder actions and draft/sent lists are local and memory-only; Trash is reversible, with confirmation, and moved mail can be restored.
- Reader with action toolbar and reply/forward draft workflows; compact composer with From menu, To/Cc/Bcc, subject, body, visible Send action, draft save and discard confirmation. Demo Send explicitly confirms simulation and never submits network mail.
- Live manual TLS account setup, recent inbox, plain-text viewer and real SMTP compose with credential prompt on each operation. No relaxed transport or secret persistence. Single account only; provider folder management and reply/forward are not available with live mail yet.
 
## Acceptance evidence required
1. Exact-head CI secret scan, compile, lint, JVM tests, and emulator smoke journeys pass.
2. Inspect emulator screenshots of drawer, inbox (light/dark), reader and composer at native size. Inspect small screen, keyboard, large font, TalkBack and physical device separately.
3. Owner checks navigation, layout, actions and their behavior on the actual APK. Any missing or unusable required workflow fails product acceptance even with green CI.
4. Live IMAP/SMTP disposable-account Android fixture, encrypted account/mail storage, process-death recovery, attachments, live server folders and multi-account integration remain mandatory open gates; this UI candidate is not functional alpha or release-ready.
 
Recording is user-provided, not checked into the repository. No real credentials or messages should appear in CI screenshots.
