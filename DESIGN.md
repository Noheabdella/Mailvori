# Mailvori — Design system
Version 0.4 · Carbon · native Android · owner-approved direction; implementation acceptance pending

## Direction
A precise, calm everyday mailbox with its own identity: near-black reading surfaces,
mint-green actions, intentional small-radius controls and clear account identity. Put
messages first. Use no copied brand assets, proprietary fonts, marketing heroes,
decorative gradients or faux functionality.

Reference method: [awesome-design-md](https://github.com/VoltAgent/awesome-design-md).
Reviewed [Superhuman analysis](https://github.com/VoltAgent/awesome-design-md/blob/main/design-md/superhuman/DESIGN.md)
(blob 0d4433aaa8d59fbd97d01721d95392fb02d1ca82: focus on the reading task, one
primary action, compact rectangles) and [Linear analysis](https://github.com/VoltAgent/awesome-design-md/blob/main/design-md/linear.app/DESIGN.md)
(blob 88bcd11faa4f050982c7e84ca70bdf43d660ed6a: neutral surface ladder, restrained
accent, precise type and hairline dividers). These analyze marketing surfaces, not
native email-client specifications. Mailvori adapts the principles into an original design.

Dark mode is the first-launch default; Light and System remain available.

## Color roles
| Role | Light | Dark |
|---|---|---|
| Canvas / reading surface | #FFFFFF | #101211 |
| Recessed surface / search | #EDF2EE | #191D1B |
| Navigation surface | #F4F7F4 | #171C19 |
| Raised surface | #E4EBE6 | #232A25 |
| Primary action | #246B48 | #A8E7C2 |
| On primary | #FFFFFF | #143524 |
| Selected container | #DDEFE4 | #243D30 |
| On selected | #174E33 | #D8F5E3 |
| Ink | #202B24 | #E8EDE9 |
| Secondary ink | #52645A | #A9B9AE |
| Divider | #D9E2DB | #303A33 |
| Outline | #718378 | #829589 |
| Error | #B32625 | #FFB4AB |

Use accent for active selection, unread dot, link and primary actions; not every
row or label. Account avatar colors may distinguish accounts; star state is
gold with semantic label. Destructive actions use confirmation, not silent loss.

## Type, spacing, components
- Native system sans (no bundled proprietary font). Header 24/30sp semibold;
  subject heading 24/31sp semibold; row sender 15/20sp medium/semibold,
  subject 14/19sp, preview 13/18sp, metadata 12/16sp; message body 16/25sp.
  Preserve Android dynamic type, no forced tiny font or fixed text height.
- 4dp rhythm; screen gutters 16dp; 8, 12, 16, 24dp gaps. 10–12dp control radius,
  14–16dp dialogs; circle initials only. 48dp minimum action targets.
- Quiet top bar: folder title, account scope, refresh and drawer; test/demo label
  stays explicit. Search is a recessed 48–56dp control; categories use a compact
  selected tint and horizontal overflow, not a stack of chip borders.
- Inbox rows: initials, strong sender, readable subject and preview; date and star
  are stable secondary details. Subtle unread surface/indicator and a distinct
  selection state; don't steal row tap from separate selection or star action.
- Pinned action bar gives Inbox, Starred and a single filled Compose button, so
  the primary action cannot cover messages; all folders in the drawer.
- Drawer: compact logo/title, current account scope, Add account, ordered
  folders, accounts, categories and settings; a distinct selected folder.
- Reader: short toolbar with Back, archive/restore, trash, read state, star;
  readable subject, sender and recipient, body; primary Reply, secondary Forward.
- Compose: visible filled Send, discard, account selector; full-width wrapped
  recipient fields below labels, separate Cc/Bcc control, subject, body and Save
  draft. Don't truncate addresses or use an icon-only Send. All input is editable.
- Live route: share theme, consistent input grouping and Send action; keep the
  secure manual account experiment explicit. Never remove screen-capture or TLS
  protections. Demo and live operations remain visibly separate.

## Release/visual review
Inspect screenshots from the actual APK at 320dp and normal handset sizes,
light/dark, long addresses and subject, keyboard and large text; verify real
action paths and contrast, not a screenshot-only clone. Retain accessibility
names and distinct onClick actions. No fake attachments/send/sync controls or
success. Product acceptance is separate from CI. Do not call a demo full mail.
