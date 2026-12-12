# Vishal Nursery • Central Sync Architecture (Firebase Auth + Cloud Firestore)

## Overview

Central Sync lets 3–4 shop phones share one dataset while keeping Room + DataStore as the complete offline-first local store. Sync is **OFF by default** (`sync_enabled = false`), leaving existing standalone and legacy Flask backup behavior unchanged when disabled.

## Layer Separation

- **Pure Kotlin Core** (`app/src/main/java/com/vishalnursery/cashmemo/domain/sync/`):
  - `SyncModels.kt`: sync enums, number modes (`Auto`, `Exact`, `Keep`), claim outcomes, status/auth/connection states, remote envelopes, `ShopSettings` allowlist, and `CentralSyncHooks`.
  - `SyncNumberingCoordinator.kt`: Firestore transaction orchestration (`Auto`, `Exact`, `Keep`) and LWW push helpers with all reads strictly before all writes.
  - `LwwResolver.kt`: deterministic last-write-wins comparison (`updatedAt`, tie-break `deviceId`), customer ledger field sanitization, and counter maxing (`max(local, server)`).
  - `LegacyRecordMatcher.kt`: content deduplication rules for `JOIN` onboarding.
  - `RemoteStore.kt`: platform-free persistence contract tested on the JVM with `FakeRemoteStore`.
- **Android + Firebase Engine** (`app/src/main/java/com/vishalnursery/cashmemo/data/sync/`):
  - `SyncPreferencesStore.kt`: isolated DataStore (`vishal_central_sync_prefs`) storing `syncEnabled`, UUID `deviceId`, per-collection nanosecond `RemoteCursor`, `settingsUpdatedAt`, and mirrored counters.
  - `FirestoreRemoteStore.kt`: Cloud Firestore implementation with **offline disk cache explicitly disabled** (`MemoryCacheSettings`).
  - `RemoteSyncApplier.kt`: Room `@Transaction` applicator using DAOs directly (never firing sync hooks or copying remote customer derived balances).
  - `FirstTimeSyncRunner.kt`: `UPLOAD_THIS_DEVICE` and `JOIN` (safety snapshot + deduplicating merge) flows.
  - `SyncController.kt`: public API (`StateFlow`s, `signIn`, `syncNow`, `claimNumberAndSave`, `resolveConflict`) + FIFO outbox flusher with exponential backoff.

## Firestore Data Model

- `bills/{billId}` — cash memos (`memoType = "CASH"`) and bookings/orders (`memoType = "ORDER"`)
- `customers/{customerId}` — customer profiles (ledger totals stripped on upload and recomputed locally on every device via `CustomerLedgerCalculator`; optional `photoBase64` compact 256×256 JPEG ≤ 40 KB when a profile photo is set, omitted when absent/removed and ignored by older app versions)
- `plantRates/{rateId}` — plant rate catalog
- `payments/{paymentId}` — customer payment records with allocations
- `notes/{noteId}` — general notes
- `todos/{todoId}` — to-do items
- `settings/shop` — shop profile/tax/UPI/footer settings (excludes Gemini API key, legacy Flask URL, sync prefs, and counters)
- `meta/counters` — monotonic `{ nextMemoNo, nextOrderNo }`
- `claims/{series}_{number}` — immutable claim lock documents (`cash_1017`, `order_105`) owned by `{ billId, deviceId }`; claims are never deleted

Every entity document carries `{ updatedAt, deleted, deletedAt, deviceId, serverUpdatedAt }`. Deletes write tombstones (`deleted = true`) so incremental queries propagate deletions reliably across offline phones.

## Numbering & Conflict Rules

- **Online `Auto`**: reads `meta/counters`, verifies `claims/{series}_{next}` is unclaimed, writes claim + bill + `next + 1` in one Firestore transaction. Idempotent if `billId` already has a remote bill.
- **Online `Exact(N)`**: checks `claims/{series}_{N}`; if owned by another `billId`, returns `ClaimResult.Taken(N, suggestion, claimedByDeviceId)` without mutating remote state.
- **Offline save**: writes Room with `NumberState.PROVISIONAL` and enqueues a FIFO `CLAIM` outbox item. When back online, outbox flushes via `Exact(provisionalNum)`:
  - Free -> `claims/{series}_{N}` written, local bill becomes `CONFIRMED`.
  - Taken -> local bill keeps its printed number and is flagged `NumberState.CONFLICT` in `sync_meta` (`claimOwner` recorded) while the outbox proceeds with later items until resolved via `resolveConflict`.

## Spark Free-Tier Quota Safeguards

1. **No Firestore disk cache**: avoids stale double caching alongside Room v6 (customer blobs live in an isolated `customer_photos` table so customer list queries stay lightweight).
2. **Cursor-based pulls & listeners**: queries filter `.whereGreaterThan("serverUpdatedAt", savedCursor)` so unchanged reconnects read minimal/zero documents.
3. **Server-confirmed cursors only**: listeners enable `MetadataChanges.INCLUDE` and advance cursors strictly on docs where `!hasPendingWrites() && serverCursor != null`.
4. **Foreground-only listeners**: `CashmemoApplication` registers `ActivityLifecycleCallbacks` and detaches all Firestore listeners cleanly in `onAppBackground()`.
5. **Chunked onboarding writes**: initial batch writes split into chunks of `<= 450` operations (under Firestore's 500-write batch limit).
6. **Zero composite indexes required**: single-field cursor filters + client-side `deleted` filtering.
