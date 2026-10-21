# Finance Tracker — Product Requirements Document

Version 1.0 · Platform: Android (Kotlin, Jetpack Compose) · Status: Draft for build

## 1. Summary

Finance Tracker is an offline-first Android app that turns bank and UPI notifications into *suggested* transactions, holds them in a pending-review queue, and records them only after the user approves. Everything runs on-device. The product promise is **trustworthy numbers**: the app never silently records a wrong financial fact.

## 2. Problem and Opportunity

Manual expense logging is abandoned within weeks. Auto-trackers that read SMS or notifications fix effort but break trust: they double-count, record failed payments, treat refunds as income and confuse available balance with transaction amount. Users then stop believing the totals.

**Opportunity:** combine automatic capture with an explicit approval step and a rigorous classification and deduplication engine, so capture is effortless and the totals are correct.

## 3. Goals and Non-Goals

### Goals

- G1. Capture at least 80% of supported-source transactions with no manual typing.
- G2. Zero silent errors: every uncertain event goes to review, never straight into totals.
- G3. Data integrity: no duplicate expenses, atomic and idempotent approvals, survive process death and reboot.
- G4. Honest balance: show a *Recorded balance*, never imply it is the live bank balance.
- G5. Privacy by default: parse locally, no raw notification text in logs or uploads.

### Non-Goals (v1)

- Bank account aggregation or any server sync.
- Reading SMS directly (v1 uses NotificationListenerService only).
- Investment tracking, bill reminders, multi-currency.
- Cloud backup beyond the user-initiated encrypted export.

## 4. Target Users

- **Primary:** Indian smartphone users aged 20–40 who pay mostly via UPI and cards and want effortless expense awareness.
- **Secondary:** Students and early-career users with a monthly budget who distrust apps that upload bank data.

## 5. Key Principles

1. A notification is *evidence* of a possible financial event, not proof of a new transaction.
2. Room is the single source of truth; UI only observes it.
3. Uncertain means pending, not recorded.
4. Every state transition is atomic and idempotent.
5. The app stays fully useful when notification access is denied or revoked.

## 6. Functional Requirements

### FR-1 Notification capture

- Request notification-listener access with a clear rationale screen.
- Filter to an allow-list of bank and UPI app packages the user enables.
- Persist every relevant raw event immediately (encrypted fields) before parsing, so parser failures never lose data.

### FR-2 Parsing and classification

Event types: DEBIT, CREDIT, REFUND, REVERSAL, FAILED, BALANCE\_ALERT, OWN\_TRANSFER, UNKNOWN.

- Extract transaction amount distinctly from available balance and reference numbers.
- Extract direction, merchant, reference ID (UTR/UPI ref), account hint (last 4), timestamp.
- Emit a confidence score. Below the threshold, mark as UNCERTAIN.
- FAILED and BALANCE\_ALERT never create a financial record; they are retained as diagnostic metadata only.

### FR-3 Deduplication

- Compute a stable fingerprint. Strong signals: reference ID, account hint, amount, direction, merchant, time window.
- The same payment seen across bank alert, UPI success and balance update must collapse into one pending item.
- Amount plus timestamp alone must never merge two items; two legitimate ₹800 purchases stay separate.
- Database unique constraints enforce the rule, not just app logic.

### FR-4 Pending-review queue

- Items show amount, direction, merchant, date and time, suggested category, safe excerpt of the original text, and an uncertainty indicator.
- Actions: Approve, Edit-then-approve, Reject.
- The queue is reviewable at any count; 4 is a *reminder* threshold, not a gate.
- Reject (detected item) and Delete (approved record) are separate actions with separate semantics.

### FR-5 Reminder notification

- Fire once when the pending count crosses 4. Maintain reminder state and a cooldown so 7 pending does not spawn repeats.
- Re-arm when the queue is cleared below the threshold.
- Lock-screen text is discreet: no amounts or merchants.
- If notification permission is denied, surface a persistent in-app pending badge.

### FR-6 Transactions and lifecycle

- Manual entry for expense, income, transfer and adjustment.
- Refund and reversal link to the original transaction (full or partial amount) instead of becoming income.
- Own-account transfers and cash withdrawals do not inflate income or expense.

### FR-7 Categories

- Default set plus user-managed categories with icon and colour.
- Used categories are archived, never hard-deleted. Rename is safe for history.
- Optional remembered merchant-to-category rules, learned from user edits.

### FR-8 Dashboard

- Income, expenses, net and **Recorded balance** for a selectable period.
- Recorded balance = opening balance + approved income − approved expenses ± adjustments, with refunds and transfers handled per FR-6.
- Always labelled as app-recorded; a help sheet explains the difference from the bank balance.

### FR-9 Privacy and security

- Local parsing only. Raw text never goes to Logcat, analytics or crash reports.
- Database encrypted at rest (SQLCipher with a Keystore-wrapped key).
- Backup rules exclude the database from auto-backup; export is user-initiated and encrypted.
- Optional biometric app lock.

## 7. Non-Functional Requirements

| Area | Requirement |
| --- | --- |
| Reliability | Pending items survive process death, reboot and low-memory kills; 0 lost events in soak test |
| Performance | Listener-to-persisted under 150 ms p95; dashboard first paint under 300 ms with 50k records |
| Battery | No periodic wake-ups beyond WorkManager reminder jobs |
| Compatibility | minSdk 26, targetSdk latest; tested on Pixel, Samsung One UI, Xiaomi MIUI/HyperOS, OnePlus |
| Accessibility | TalkBack labels, 48dp targets, dynamic font scaling |
| Quality | Parser precision ≥ 98% and recall ≥ 90% on the golden corpus |

## 8. Success Metrics

- **Accuracy:** user-edit rate on approved items under 15%; wrong-amount reports under 0.5%.
- **Integrity:** duplicate-expense rate 0 in automated tests, under 0.1% in the field.
- **Engagement:** 7-day review rate (pending cleared within 24h) above 60%.
- **Trust:** crash-free sessions ≥ 99.5%; notification-access retention at day 30 above 70%.

## 9. Risks and Mitigations

| Risk | Mitigation |
| --- | --- |
| Banks change message templates | Versioned, data-driven parser rules; UNKNOWN fallback; remote-free rule updates shipped via app releases |
| OEM battery killers stop the listener | Onboarding guide per OEM, rebind logic, health check screen |
| Play Store policy on notification access | Narrow declared purpose, in-app disclosure, no data leaves device |
| Misclassified credits (refund vs income) | Confidence scoring plus review-first flow |
| Local DB loss on device change | Encrypted export and import in v1.1 |

## 10. Release Plan

- **Alpha (internal):** manual entry, categories, dashboard.
- **Beta (closed):** notification capture, pending queue, parser for top 5 banks and 2 UPI apps.
- **v1.0:** dedup, lifecycle linking, reminders, encryption, full test checklist green.
- **v1.1:** encrypted export and import, merchant rules, home-screen widget.

## 11. Release Gate Checklist

- Same notification delivered twice creates one pending item.
- Failed payment creates no expense.
- Refund never inflates ordinary income.
- Transaction amount extracted, not available balance.
- Four pending items trigger exactly one reminder.
- Two rapid approve taps create one record.
- Pending items survive process kill and reboot.
- Archived category leaves history valid.
- Unknown message never becomes a transaction.
- Debit, failure and later reversal of ₹1,000 nets to the correct expense and balance.

## 12. Open Questions

- Support multiple accounts in v1, or single account plus cash?
- Should merchant-to-category learning be on-device only (assumed yes)?
- Which banks and UPI apps form the launch allow-list?
