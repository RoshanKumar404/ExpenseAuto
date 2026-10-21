# Finance Tracker — Feature Tickets

Epics, user stories, acceptance criteria and estimates. Sizes: S ≤ 1 day, M ≈ 2–3 days, L ≈ 1 week. Priority: P0 must ship, P1 should ship, P2 later.

## Epic Overview

| Epic | Name | Priority |
| --- | --- | --- |
| E1 | Foundation: data layer and architecture | P0 |
| E2 | Manual transactions and categories | P0 |
| E3 | Dashboard and recorded balance | P0 |
| E4 | Notification capture | P0 |
| E5 | Parsing and classification | P0 |
| E6 | Deduplication and lifecycle | P0 |
| E7 | Pending queue and approval | P0 |
| E8 | Reminders | P1 |
| E9 | Security and privacy | P0 |
| E10 | Quality, observability, release | P0 |

---

## E1 — Foundation

### FT-101 Project scaffold and module structure (S, P0)

**As a** developer, **I want** a modular multi-layer project **so that** features stay isolated and testable.

- Modules: `app`, `core:model`, `core:database`, `core:common`, `feature:*`, `parser`.
- Hilt DI, Kotlin coroutines, version catalog, detekt and ktlint in CI.
- **AC:** clean build in CI; `parser` module has no Android dependencies.

### FT-102 Room schema v1 and migrations harness (M, P0)

- Entities: `TransactionEntity`, `PendingTransactionEntity`, `RawEventEntity`, `CategoryEntity`, `AccountEntity`, `TransactionLinkEntity`, `ReminderStateEntity`.
- Money stored as `Long` paise; time as epoch millis plus zone id.
- Export schema JSON; auto-migration tests via `MigrationTestHelper`.
- **AC:** schema exported and committed; migration test passes for each version bump.

### FT-103 Repository layer exposing Flow (M, P0)

- Repositories return `Flow` and suspend writes; no Entity leaks to UI (mapped to domain models).
- **AC:** unit tests with in-memory Room; UI layer imports only domain models.

---

## E2 — Manual Transactions and Categories

### FT-201 Add, edit, delete manual transaction (M, P0)

**AC:**

- Amount validated as positive paise; type is expense, income, transfer or adjustment.
- Edit and delete update dashboard reactively without manual refresh.
- Deleting an approved record asks for confirmation and is a soft delete (audit retained).

### FT-202 Category management (M, P0)

- Seed defaults on first run via a versioned seeding step.
- Create, rename, recolour, archive. Archived categories hidden from pickers but resolve for history.
- **AC:** archiving a category used by 200 transactions leaves all 200 rendering correctly.

### FT-203 Transaction list with filters (M, P1)

- Paging 3 over Room, filter by period, category, type; grouped by day.
- **AC:** 50k rows scroll without jank; filter state survives rotation.

---

## E3 — Dashboard and Recorded Balance

### FT-301 Recorded balance calculation (M, P0)

- Single SQL aggregate per period; formula: opening + approved income − approved expenses ± adjustments, refunds netted against linked expense, transfers excluded.
- **AC:** property-based test over random transaction sets matches a reference implementation.

### FT-302 Dashboard UI (M, P0)

- Income, expense, net, recorded balance, top categories, period switcher.
- Info sheet explaining *Recorded balance vs bank balance*.
- **AC:** never labelled "Balance" alone; Compose previews and screenshot tests for empty, normal and large-number states.

### FT-303 Opening balance and account setup (S, P0)

- Single account plus cash in v1; opening balance editable with audit entry.

---

## E4 — Notification Capture

### FT-401 NotificationListenerService with consent flow (M, P0)

- Rationale screen, deep link to system settings, state detection when access is revoked.
- **AC:** denial and revocation leave the app fully usable and show a non-blocking banner.

### FT-402 Package allow-list and noise filter (S, P0)

- User-enabled sources; ignore ongoing, group-summary and non-financial notifications.

### FT-403 Durable raw-event inbox (M, P0)

- On `onNotificationPosted`, extract the minimum fields and insert a `RawEventEntity` in one fast write, then enqueue processing via WorkManager (expedited, unique per raw id).
- Encrypted text column; no logging of content.
- **AC:** kill the process right after the callback and the event is still processed on restart; 0 lost events in a 1,000-event soak.

### FT-404 Listener health and rebind (S, P1)

- `requestRebind` on disconnect, health screen, OEM battery-optimisation guidance (Xiaomi, Samsung, OnePlus, Oppo, Vivo).

---

## E5 — Parsing and Classification

### FT-501 Parser engine (L, P0)

- Pure Kotlin module. Pipeline: normalise text → match bank rule → extract fields → classify → score confidence.
- Rules are data (regex plus field maps, versioned), one file per bank or UPI app.
- Amount extraction is anchored by keywords (`debited`, `credited`, `Rs`, `INR`, `₹`) and explicitly excludes `Avl Bal`, `Available balance`, `Ref No`, and masked account numbers.
- **AC:** `"₹5,000 credited; available balance ₹18,450"` yields 500000 paise, never 1845000.

### FT-502 Event type classifier (M, P0)

- Types: DEBIT, CREDIT, REFUND, REVERSAL, FAILED, BALANCE\_ALERT, OWN\_TRANSFER, UNKNOWN.
- Policy table: only DEBIT, CREDIT, REFUND, REVERSAL, OWN\_TRANSFER can create pending items.
- **AC:** FAILED and BALANCE\_ALERT never reach the pending queue.

### FT-503 Golden corpus and parser test suite (L, P0)

- 300+ anonymised samples per supported source, labelled with expected type and fields.
- Parameterised tests, precision and recall report in CI, regression gate.
- **AC:** precision ≥ 98%, recall ≥ 90% before beta.

### FT-504 Confidence scoring and UNKNOWN handling (S, P1)

- Low confidence sets `needsReview = true` and shows an uncertainty chip.

---

## E6 — Deduplication and Lifecycle

### FT-601 Fingerprint and unique constraint (M, P0)

- Primary key: reference ID when present. Fallback: hash of account hint, direction, amount, merchant token, and a 5-minute bucket with a neighbouring-bucket check.
- `UNIQUE(fingerprint)` in Room with `INSERT OR IGNORE` semantics.
- **AC:** same notification twice produces one row; two real ₹800 purchases 90 seconds apart with different merchants produce two rows.

### FT-602 Cross-source merge (L, P0)

- Bank debit, UPI success and balance update merge into one pending item with `sources[]` evidence; balance alerts only enrich, never create.
- Late-arriving first notification merges into an existing item rather than duplicating it.
- **AC:** scripted ₹800 scenario in all 6 arrival orderings yields exactly one pending item.

### FT-603 Lifecycle linking: refund, reversal, partial refund (L, P0)

- `TransactionLinkEntity(originalId, relatedId, kind, amount)`.
- Candidate matching by reference ID first, then merchant, amount and time window; ambiguity goes to the user.
- **AC:** ₹1,000 debit, failure, then reversal nets to ₹0 expense and the correct balance; a ₹300 partial refund reduces the expense to ₹700.

### FT-604 Own-account transfer and cash withdrawal handling (M, P1)

- Detect via account hints and keywords; propose Transfer type with user confirmation.

---

## E7 — Pending Queue and Approval

### FT-701 Pending queue screen (M, P0)

- Card shows amount, direction, merchant, date and time, suggested category, safe excerpt, uncertainty chip.
- Reachable at any count including zero and one.
- **AC:** ViewModel state derived only from Room `Flow`.

### FT-702 Atomic idempotent approval (M, P0)

- Single `@Transaction`: `UPDATE pending SET status=APPROVED WHERE id=? AND status=PENDING`; insert the confirmed record only if the update affected one row.
- Approval request id guards retried and double taps; UI disables the button on first tap.
- **AC:** 50 concurrent approvals of one item create one record.

### FT-703 Edit then approve (S, P0)

- Edit amount, type, category, merchant, time; keeps original parsed values for audit.

### FT-704 Reject vs delete (S, P0)

- Reject marks pending as REJECTED and keeps the fingerprint so the same event does not reappear.
- Delete is a separate confirmed-record action with undo snackbar.

### FT-705 Bulk actions and category memory (M, P2)

- Multi-select approve; learn merchant-to-category from edits (on-device).

---

## E8 — Reminders

### FT-801 Threshold reminder with state machine (M, P1)

- States: ARMED → NOTIFIED → (cooldown) → ARMED when pending drops below 4. Stored in `ReminderStateEntity`.
- Triggered from the same transaction that inserts the 4th pending item.
- **AC:** 3→4 notifies once; 4→7 does not re-notify within cooldown; dismissal does not lose the queue.

### FT-802 Discreet lock-screen content and in-app badge (S, P1)

- Public version shows "Transactions to review" only; persistent badge when permission denied.

---

## E9 — Security and Privacy

### FT-901 Encrypted database (M, P0)

- SQLCipher with a random passphrase wrapped by an Android Keystore key.

### FT-902 Backup rules and log hygiene (S, P0)

- `android:allowBackup="false"` or explicit exclusion rules; Timber tree strips content; lint rule banning raw notification logging.

### FT-903 Biometric app lock (S, P2)

### FT-904 Privacy screen and data wipe (S, P1)

- Explain what is read, delete-all-data action, FLAG\_SECURE option.

---

## E10 — Quality, Observability, Release

### FT-1001 Test pyramid and CI (M, P0)

- Unit (parser, domain), Room instrumented, ViewModel tests with Turbine, Compose UI tests, screenshot tests.

### FT-1002 Process-death and reboot test (S, P0)

- Instrumented script: insert pending, kill, restart, verify; reboot on a device farm run.

### FT-1003 Privacy-safe diagnostics (S, P1)

- Crash reporting with scrubbed payloads; parser-miss counters that record only the template hash, never text.

### FT-1004 Play Store compliance pack (S, P0)

- Notification-access disclosure, data-safety form, privacy policy.

---

## Definition of Done (all tickets)

- Acceptance criteria met and demonstrated.
- Unit tests added; no regression in golden corpus.
- No raw notification text in logs or analytics.
- State derived from Room; no duplicated in-memory copies.
- Accessibility labels present on new UI.
- Code reviewed by one other reviewer, CI green.

## Dependency Map

FT-102 → FT-103 → FT-201/202 → FT-301/302. FT-403 → FT-501 → FT-502 → FT-601 → FT-602 → FT-701 → FT-702. FT-603 depends on FT-601 and FT-702. FT-801 depends on FT-701.
