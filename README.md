# Mailvori
Your mail. Your rules.

Android email client in development, intended to become open source. Version 0.1.0-dev is a **sample-data UI and domain-model scaffold**, not a usable email client. It makes no network connections, has no authentication, and cannot send mail. Preview inbox, selection, reader and draft state are retained in memory across Activity configuration recreation. Process death still clears preview state; encrypted durable storage is not implemented. Do not enter sensitive information.

## Build locally
Install Android Studio, Android SDK Platform 35, JDK 17, and Gradle 8.11.1. Open this folder as a Gradle project, or run `gradle :app:assembleDebug` from its root. A successful build produces `app/build/outputs/apk/debug/app-debug.apk`. No Gradle wrapper is bundled: generate it locally with `gradle wrapper --gradle-version 8.11.1` before committing to Git. The Android build has not been run in the creation environment.

## Current scope
Compose sample inbox, reader, ephemeral composer, account multi-selection, empty default Personal and Work groups, custom account groups, category creation, search, filtering, sorting, and starring. Category assignment, persistence, and actual email delivery are not implemented. The preview uses a memory-only `MailboxStore` and account-scoped `AccountMailbox` for listing, reading and changing flags. This is not an authenticated provider; real adapters must perform network I/O off the UI thread and use encrypted storage. Run selection, account-isolation and transport policy checks with `gradle :core:model:check`.

See [roadmap](ROADMAP.md), [security](SECURITY.md), and [architecture](docs/architecture.md). Apache 2.0 is proposed, but no open-source license has been finalized or granted yet. Working name also pending clearance.

## Experimental mail transport (not enabled in the app)
The separate TLS-only IMAP/SMTP adapter uses pinned Eclipse Angus Jakarta Mail 2.0.5. It implements limited inbox headers, UID/UIDVALIDITY-scoped single-part plain-text reading, and single-recipient plain-text SMTP submission. It requires verified TLS and mandatory STARTTLS when configured; no certificate override or automatic retry of uncertain submissions. This is not wired to the Android account setup, network permission, credential storage or sync. Do not use real mailbox credentials. Actual authenticated server exchange, invalid certificate rejection, Android runtime compatibility, bounded untrusted MIME handling, dependency verification and license notices remain release gates. Upstream: https://eclipse-ee4j.github.io/angus-mail/Android and https://github.com/eclipse-ee4j/angus-mail/releases/tag/2.0.5.
