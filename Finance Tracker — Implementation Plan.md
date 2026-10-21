# Finance Tracker — Implementation Plan and System Design

Android architecture, data design, key algorithms, phased delivery and test strategy. Written to be built from directly.

## 1. Architecture Overview

**Pattern:** Clean-ish layered architecture, unidirectional data flow, single source of truth in Room.

**Pipeline:** NotificationListenerService → RawEvent inbox (Room) → WorkManager job → Parser → Classifier → Dedup and merge → Pending queue (Room) → Reminder state machine → User review → Approved transactions (Room) → Repository `Flow` → ViewModel `StateFlow` → Compose UI.

**Why persist raw events first:** the listener callback runs on the main thread inside a service that Android can kill at any time. The callback does the minimum (extract fields, one insert, enqueue work) and returns. All heavy work happens in a retriable background job, so process death never loses an event.

### Layers and responsibilities

| Layer | Responsibility | Depends on |
| --- | --- | --- |
| `app` | Application class, Hilt graph, navigation host, service declarations | all |
| `feature:dashboard`, `feature:queue`, `feature:transactions`, `feature:categories`, `feature:settings` | Compose screens, ViewModels, UI state | `core:domain` |
| `core:domain` | Domain models, use cases, repository interfaces | `core:model` |
| `core:data` | Repository implementations, mappers, reminder state machine | `core:database`, `parser` |
| `core:database` | Room, DAOs, migrations, SQLCipher factory | `core:model` |
| `parser` | Pure Kotlin parsing, classification, fingerprinting (no Android imports) | `core:model` |
| `capture` | NotificationListenerService, work scheduling | `core:data` |
| `core:common` | Dispatchers, Result types, time provider, logging facade | none |

Rules: features never touch DAOs; the `parser` module stays JVM-only so it is unit-testable in milliseconds and fuzzable; time and dispatchers are injected for deterministic tests.

## 2. Data Design

### Tables

- **RawEventEntity**: `id`, `packageName`, `postTime`, `textEncrypted`, `contentHash`, `status` (NEW, PROCESSING, DONE, FAILED), `attempts`. Retained 30 days then purged.
- **PendingTransactionEntity**: `id`, `fingerprint` (UNIQUE), `refId?`, `amountPaise`, `direction`, `eventType`, `merchant?`, `accountHint?`, `occurredAt`, `categoryId?`, `confidence`, `needsReview`, `status` (PENDING, APPROVED, REJECTED), `evidenceJson`.
- **TransactionEntity**: `id`, `amountPaise`, `type`, `categoryId`, `title`, `merchant?`, `occurredAt`, `zoneId`, `accountId`, `source`, `fromPendingId? UNIQUE`, `deletedAt?`.
- **TransactionLinkEntity**: `id`, `originalId`, `relatedId`, `kind` (REFUND, REVERSAL), `amountPaise`.
- **CategoryEntity**: `id`, `name`, `kind`, `icon`, `color`, `isDefault`, `isArchived`.
- **AccountEntity**: `id`, `name`, `type` (BANK, CASH), `openingBalancePaise`, `hint?`.
- **ReminderStateEntity**: singleton row with `state`, `lastNotifiedAt`, `cooldownUntil`.

### Key constraints

- `UNIQUE(PendingTransaction.fingerprint)` makes duplicate delivery harmless at the database level.
- `UNIQUE(Transaction.fromPendingId)` makes duplicate approval impossible even if app logic fails.
- Indices: `(occurredAt)`, `(categoryId, occurredAt)`, `(status)`, `(refId)`.
- Money is `Long` paise everywhere. Time is epoch millis plus zone id; month boundaries are computed in the stored zone, so travel and time-zone changes do not rewrite history.

## 3. Core Flows in Detail

### 3.1 Capture path

1. `onNotificationPosted` checks the package allow-list and ongoing and group flags.
2. It builds a `contentHash` of package plus title plus text plus rounded postTime, and inserts `RawEvent` with `INSERT OR IGNORE`.
3. It enqueues `ProcessRawEventWorker` as unique work keyed by the raw id (expedited, with exponential backoff).
4. Android may redeliver a notification; the hash makes the second insert a no-op.

### 3.2 Processing worker

Within one Room `@Transaction` per event:

1. Parse into `ParsedEvent(type, amount, refId, merchant, accountHint, ts, confidence)`.
2. Apply the policy table: FAILED and BALANCE\_ALERT end here (optionally enrich an existing pending item, never create one).
3. Compute the fingerprint and look up candidates (see 3.3).
4. Merge into an existing pending item or insert a new one.
5. Evaluate the reminder state machine in the same transaction.
6. Mark the raw event DONE.

On any exception the raw event goes to FAILED after N attempts and is shown in a diagnostics screen as "unrecognised", never silently dropped.

### 3.3 Deduplication algorithm

1. **Strong match:** same `refId` (UTR/UPI ref) → same payment, merge.
2. **Weak match:** no refId on one side. Candidate when direction, amount and account hint agree and `|Δt| ≤ 5 minutes`. Score it with merchant token similarity and source complementarity (a bank alert plus a UPI app success is the expected pair).
3. Score above the high threshold merges automatically. In the grey zone, keep both as separate pending items and flag "possible duplicate" for the user rather than risk hiding a real purchase.
4. Two identical amounts with different merchants, or from the same source within seconds, never merge.

Design choice: wrongly *keeping* a duplicate is recoverable (user rejects one); wrongly *merging* two real payments loses data silently. The algorithm is deliberately biased toward the recoverable failure.

### 3.4 Approval path (idempotent)

One DAO `@Transaction`:

1. `UPDATE pending SET status='APPROVED' WHERE id=:id AND status='PENDING'` and read the affected row count.
2. If the count is 1, insert the `TransactionEntity` with `fromPendingId=:id`. If 0, return `AlreadyHandled`.
3. If it is a REFUND or REVERSAL, insert a `TransactionLinkEntity` in the same transaction.

UI side, the first tap flips an in-flight flag in the ViewModel and the button disables; the database remains the real guard.

### 3.5 Reminder state machine

- **ARMED:** pending count < 4.
- Insert makes count reach 4 while ARMED → post notification, go to **NOTIFIED**, set `cooldownUntil`.
- Count grows further while NOTIFIED → no new notification (optionally update the existing one silently).
- Count falls below 4 → back to **ARMED**.
- A daily WorkManager nudge may re-notify only if still NOTIFIED and the cooldown has expired.

The queue lives in Room, so dismissing the notification loses nothing.

### 3.6 Lifecycle: reversal and refund

Scenario: ₹1,000 debit, failure notice, then bank reversal.

1. Debit creates a pending DEBIT. The failure notice with the same refId marks the pending item `FAILED_EXTERNALLY` and drops it from the queue, so no expense exists.
2. If the user had already approved the debit, the later REVERSAL matches by refId, proposes a linked reversal, and on approval nets the expense to ₹0.
3. Partial refunds link with their own `amountPaise`; the effective expense is original minus the sum of linked refunds.

## 4. Android-Specific Engineering

- **Listener resilience:** call `requestRebind` in `onListenerDisconnected`; a health check screen shows last event time and permission state; OEM-specific guidance for autostart and battery settings.
- **Process death:** nothing important is held in memory; ViewModels use `SavedStateHandle` only for transient UI state.
- **Threading:** callbacks hand off immediately; Room writes on `Dispatchers.IO`; heavy parsing on `Dispatchers.Default`.
- **Compose state:** screens collect `StateFlow` with `collectAsStateWithLifecycle`; immutable UI state classes; one-shot events via `Channel`.
- **Paging:** Paging 3 with Room source for the transaction list.
- **Dashboard queries:** aggregate SQL (`SUM` with `CASE`) rather than loading rows; combined into one `Flow` with `combine`.
- **Encryption:** SQLCipher with a random passphrase wrapped by a Keystore AES key; raw text columns encrypted additionally in case of future export.
- **Backup:** exclude the database from auto-backup; v1.1 adds user-initiated encrypted export and import.
- **Notification channels:** a low-importance "Review reminders" channel; public version of the notification for lock screen.

## 5. Parser Design

- Rules live as versioned data per sender: `{senderPatterns, templates[], fieldRegexes, classifierKeywords}`.
- Normalise first: strip diacritics and zero-width characters, collapse whitespace, unify `Rs.`, `INR`, `₹`, and Indian digit grouping (`1,00,000`).
- Amount extraction is **anchored** to the action keyword and currency token; any number preceded by `bal`, `available`, `avl`, `limit`, `ref`, `a/c` is excluded.
- Classification is keyword-and-template based with negative rules (`failed`, `declined`, `reversed`, `refund`) evaluated first.
- Output includes confidence; unknown template hash is counted (privacy-safe) so new templates can be prioritised.
- Fuzz tests mutate whitespace, case and digit grouping to catch brittleness.

## 6. Phased Delivery

### Phase 0 — Foundations (Week 1)

FT-101, FT-102, FT-103, CI with lint and detekt, base design system in Compose. **Exit:** schema v1 exported, migration test green, empty app navigates.

### Phase 1 — Manual tracker (Weeks 2–3)

FT-201, FT-202, FT-203, FT-301, FT-302, FT-303. **Exit:** fully usable manual finance tracker, recorded balance verified by property tests. Internal alpha.

### Phase 2 — Capture and parsing (Weeks 4–6)

FT-401, FT-402, FT-403, FT-501, FT-502, FT-503 (initial 3 banks plus 1 UPI app). **Exit:** raw events persist through process kill; parser metrics meet gate on the corpus.

### Phase 3 — Queue, approval, dedup (Weeks 7–9)

FT-701, FT-702, FT-703, FT-704, FT-601, FT-602. **Exit:** ₹800 scenario passes all arrival orders; 50-way concurrent approval creates one record. Closed beta.

### Phase 4 — Lifecycle and reminders (Weeks 10–11)

FT-603, FT-604, FT-801, FT-802, FT-504. **Exit:** debit-fail-reversal scenario correct; reminder state machine tested.

### Phase 5 — Hardening and release (Weeks 12–14)

FT-901, FT-902, FT-904, FT-404, FT-1001–1004, expand corpus to 8 banks. **Exit:** release gate checklist 10/10, crash-free ≥ 99.5% in beta, Play compliance pack complete.

## 7. Test Strategy

| Level | Scope | Tools |
| --- | --- | --- |
| Unit | Parser, classifier, fingerprinting, balance math, reminder state machine | JUnit5, Kotest, property-based generators |
| DAO and migration | Constraints, idempotent approval, migrations | Room testing, in-memory DB |
| Concurrency | 50-thread approve, concurrent listener inserts | `runTest`, coroutine fan-out |
| ViewModel | State derived from fake repositories | Turbine, MockK |
| UI | Queue, dashboard, category flows | Compose test, screenshot tests |
| System | Process kill, reboot, permission revoke, OEM matrix | Instrumented tests, device farm |

**Golden corpus:** versioned, anonymised, labelled messages; CI fails on any precision or recall regression.

## 8. Observability Without Leaking Data

- Counters only: events received, parsed, unknown, merged, failed; keyed by template hash and parser version, never content.
- Crash reports scrubbed through a redacting logger; lint rule bans logging notification fields.
- A local diagnostics screen lets users see unrecognised events and optionally share a redacted sample.

## 9. Key Decisions and Trade-offs

| Decision | Choice | Reason |
| --- | --- | --- |
| Source of truth | Room only | Reactive UI, process-death safe |
| Capture mechanism | NotificationListener only | Avoids restricted SMS permissions on Play |
| Dedup bias | Prefer keeping a duplicate | Recoverable error beats silent data loss |
| Parser rules | Data-driven, in-app | No server, privacy preserved |
| Balance | "Recorded balance" | Honest about what the app can know |
| Money type | Long paise | No floating-point error |
| Pending vs transactions | Separate tables | Totals only ever read approved data |

## 10. Risks and Open Decisions

- Template drift per bank: mitigated by data-driven rules and unknown-template counters.
- OEM background restrictions: onboarding guidance and health check; cannot be fully solved in software.
- Multi-account scope: v1 ships single bank account plus cash; schema already carries `accountId`.
- SQLCipher licensing and APK size: evaluate against Room with application-level field encryption before Phase 5.
- Decide launch allow-list of banks and UPI apps before Phase 2.
