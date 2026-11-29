# Notification Listening & Filtering Pipeline

ExpenseAuto captures bank and UPI notifications locally on-device using a four-stage pipeline: **Listen -> Filter -> Queue -> Parse & Calibrate**.

```mermaid
flowchart TD
    A["Android Notification Posted"] --> B{"Ongoing or Group Summary?"}
    B -- Yes --> Z["Ignore"]
    B -- No --> C["Extract Title and Full Body (EXTRA_MESSAGES / BIG_TEXT / TEXT_LINES / TEXT)"]
    C --> D["TextNormalizer.normalize (Cap 2000 chars, strip Bidi & zero-width)"]
    D --> E{"KnownBankRules.isAllowedSource"}
    E -- "Active Bank/UPI Package" --> G["saveRawNotification (Room raw_events + SHA-256 dedup)"]
    E -- "Non-SMS Third-Party App" --> Z
    E -- "Trusted SMS_PACKAGES" --> F{"Matches Active Sender or Financial Keyword?"}
    F -- No --> Z
    F -- Yes --> G
    G --> H["Enqueue ProcessRawEventWorker (WorkManager)"]
    H --> I["EventClassifier.classify + ParserEngine.parse"]
    I --> J{"EventType?"}
    J -- "UNKNOWN" --> K["Mark RawEvent DONE"]
    J -- "FAILED" --> L["Auto-reject matching PENDING debit"]
    J -- "BALANCE_ALERT" --> M["Update BankBalanceSnapshot & calibrate opening balance"]
    J -- "DEBIT / CREDIT / REFUND / REVERSAL / TRANSFER" --> N["Update BankBalanceSnapshot (if Avl Bal present)"]
    N --> O["Fingerprint & 5-min DeduplicationEngine check"]
    O --> P["Auto-categorize (Learned merchant or SmartCategorizer)"]
    P --> Q["Insert PENDING row -> User Approves -> Calibrate Total Balance"]
```

---

## 1. Notification Listening (`ExpenseNotificationListener`)

File: `app/src/main/java/com/example/expenseauto/service/ExpenseNotificationListener.kt`  
Manifest: `BIND_NOTIFICATION_LISTENER_SERVICE` in `app/src/main/AndroidManifest.xml`

When Android posts a notification (`onNotificationPosted`):
1. **System noise skip**: Ignores ongoing notifications (`FLAG_ONGOING_EVENT`, e.g., media players) and group summaries (`FLAG_GROUP_SUMMARY`).
2. **Title extraction (`extractTitle`)**: Reads `EXTRA_TITLE`, falling back to `EXTRA_CONVERSATION_TITLE` and `EXTRA_SUB_TEXT` (capped at 200 chars).
3. **Full body extraction (`extractBestNotificationText`)**: Picks the longest non-empty text across:
   - `EXTRA_MESSAGES` (latest message in Android `MessagingStyle` notifications such as Google Messages)
   - `EXTRA_BIG_TEXT` (expanded SMS/bank body so trailing balance text is not cut off)
   - `EXTRA_TEXT_LINES` (inbox-style lines)
   - `EXTRA_TEXT` (standard single-line body)
4. **Sanitization (`TextNormalizer.normalize`)**: Caps raw text at `2000` characters, strips invisible zero-width and bidirectional override characters (`\u202E`, `\u200B`, etc.), decomposes diacritics, and collapses whitespace.

If the listener disconnects, `onListenerDisconnected()` calls `requestRebind(...)`.

---

## 2. Source & Bank Filtering (`KnownBankRules.isAllowedSource`)

File: `parser/src/main/kotlin/com/example/expenseauto/parser/BankRule.kt`

Before storing anything, the listener fetches the user's enabled bank IDs and custom bank rules from `AccountRepository` and runs `KnownBankRules.isAllowedSource(...)`:

1. **Reject blank input**: Blank text or missing `packageName` returns `false`.
2. **Active Bank / UPI App Package**: If `packageName` matches an enabled rule's `packageNames` (for example HDFC, SBI, ICICI, Canara, Google Pay, PhonePe, Paytm, CRED), it returns `true`.
3. **Trusted SMS App Gate**: If `packageName` is **not** in `SMS_PACKAGES` (Google Messages, Samsung Messages, AOSP/OEM MMS), it immediately returns `false`. Non-SMS apps (such as WhatsApp, Instagram, or browsers) cannot spoof bank alerts via sender strings.
4. **Bank Sender Token Match (inside `SMS_PACKAGES`)**:
   - Checks `senderPatterns` (e.g., `CANBNK`, `HDFCBK`, `SBIBNK`) with non-alphanumeric token boundaries in `title` (and in `text` only for codes of length `>= 5` to avoid matching ordinary words like `"Bob"`).
   - If the user filtered `activeBankIds` and the SMS matches a **disabled** bank rule, it returns `false`.
5. **Financial Keyword Fallback (inside `SMS_PACKAGES`)**: If no specific bank matched (and no disabled bank matched), allows the SMS if `FINANCIAL_KEYWORD_REGEX` detects terms like `debited`, `credited`, `dr./cr. + currency`, `avl bal`, `bal inr/rs`, `upi:`, or `utr`.

---

## 3. Durable Raw Queue & Deduplication

Files:
- `core/data/src/main/java/com/example/expenseauto/core/data/repository/PendingTransactionRepository.kt`
- `app/src/main/java/com/example/expenseauto/worker/ProcessRawEventWorker.kt`

1. **`saveRawNotification`**:
   - Preserves the sender title with the body (`"$title\n$text"`).
   - Computes a SHA-256 `contentHash` (`"$packageName\u0000$title\u0000$text"`).
   - Deduplicates rapid re-deliveries within 120 seconds, then inserts a `RawEventEntity` (`status = NEW`) into Room.
2. **Background Worker**: `ProcessRawEventWorker.enqueue` schedules unique WorkManager work (`ExistingWorkPolicy.KEEP`, exponential backoff up to 3 retries) so parsing survives process death.

---

## 4. Classification, Extraction & Balance Sync

Files:
- `parser/src/main/kotlin/com/example/expenseauto/parser/EventClassifier.kt`
- `parser/src/main/kotlin/com/example/expenseauto/parser/ParserEngine.kt`
- `parser/src/main/kotlin/com/example/expenseauto/parser/SmartCategorizer.kt`

Inside `PendingTransactionRepositoryImpl.processRawEvent`:

1. **Classification (`EventClassifier.classify`)**:
   - Filters out promotional/phishing alerts unless explicit transaction verbs are present.
   - Evaluates precedence: `FAILED` → `REVERSAL` → `REFUND` → `OWN_TRANSFER` → `DEBIT` / `CREDIT` (including `Dr.` / `Cr.` abbreviations, while ignoring `"credit card"`/`"credit limit"` noise) → standalone `BALANCE_ALERT`.
2. **Field Extraction (`ParserEngine.parse`)**:
   - `amountPaise`: Extracts the transaction amount (bounded by `MAX_VALID_PAISE`), skipping balance/limit clauses (`Avl Bal`, `Bal INR`, `Avl limit`, etc.).
   - `availableBalancePaise`: Extracts reported available bank balance (`Avl Bal`, `Available Balance`, `Bal INR`, `Clear Bal`, etc.), ignoring `minimum balance` and `Avl/credit limit`.
   - `refId`, `accountHint`, `merchant`, and `confidence`.
3. **Post-Parse Actions**:
   - **`FAILED`**: Auto-rejects a matching `PENDING` debit within 5 minutes or matching `refId`.
   - **Available Balance Capture**: Any non-`UNKNOWN` event with `availableBalancePaise` updates `AccountRepository.updateReportedBankBalance(...)` (ignoring out-of-order older timestamps).
   - **`BALANCE_ALERT`**: Calibrates `primary_account` opening balance immediately without creating a transaction row.
   - **`DEBIT` / `CREDIT` / `REFUND` / `REVERSAL` / `OWN_TRANSFER` (`amountPaise > 0`)**: Checks `FingerprintGenerator` and `DeduplicationEngine` (5-minute merge / possible-duplicate detection), assigns a category via learned merchant history or `SmartCategorizer`, and saves a `PendingTransactionEntity` for user review. Approving calibrates `recordedBalancePaise` against the synced bank balance without double-counting.
