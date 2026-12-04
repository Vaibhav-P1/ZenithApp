# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Zenith is a single-module Android study timer (`:app`, package `com.example.zenith`, minSdk 26, compile/target 35) built with Kotlin, Jetpack Compose, Hilt, Room and Firebase (Auth, Firestore, Analytics). Google sign-in uses Credential Manager. The Firebase project is on the **Spark (free) plan**: Cloud Functions, TTL policies and WorkManager-style paid/backend additions are deliberately out of scope.

## Commands

Run from the repo root (Windows; use `./gradlew` in Git Bash, `gradlew.bat` in cmd). JDK 21 is used locally.

```
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease          # R8 minify + shrink; signed with the DEBUG key (no release keystore yet)
./gradlew :app:testDebugUnitTest        # JVM tests (src/test)
./gradlew :app:assembleDemo             # demo build for store screenshots (offline fake account, never uploaded)
./gradlew :app:testDemoUnitTest         # src/test plus src/testDemo (the demo history generator)
./gradlew :app:testDebugUnitTest --tests "com.example.zenith.domain.time.SessionSplitterTest"
./gradlew :app:connectedDebugAndroidTest   # needs an emulator/device (src/androidTest); Room, repositories, migrations
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.zenith.data.repository.StudyRepositoryScopingTest
```

Firestore security-rule tests (local emulator only, throwaway project id `zenith-rules-test`; needs Node, Java and the Firebase CLI):

```
cd firebase && npm install && npm test
```

Known environment issue: `:app:lintDebug` crashes inside the Compose lint detector (`IncompatibleClassChangeError`, AGP 8.7.3). It is not an app defect; do not "fix" it by upgrading tooling unasked.

Instrumented tests uninstall the app afterwards. `adb` is not on PATH in Git Bash; it lives in `%LOCALAPPDATA%\Android\Sdk\platform-tools`.

## Architecture (the parts that span files)

**The running timer lives in Room, not in the service.** `ActiveSessionRepository` owns a single `active_session` row (+ `active_interval` rows) and every mutation is one Room transaction. `StudyTimerService` is only a driver: it starts/pauses/resumes/stops that row, writes a 30 s heartbeat, enforces the 12 h cap, and shows the notification (system chronometer). `HomeViewModel` derives timer state from the same row, so state survives process death. Elapsed time uses the monotonic clock (`SystemClock.elapsedRealtime`); wall-clock time is only used to place intervals on days. Do not reintroduce in-memory timer state.

**Recovery is a pure policy.** `domain/timer/TimerRecovery.decide(...)` decides resume / leave / finalize-at-time after process death, reboot (boot count or monotonic reset) or the cap. Both the service (null-intent restart) and `HomeViewModel` (app open) call it. The 5-minute grace window applies only to automatic service restarts; reopening the app never discards time.

**Ending a session goes through `SessionCompleter`**: finalize in Room (idempotent, concurrent-safe; unique `(clientSessionId, segmentIndex)` prevents duplicate rows), emit a `SessionEvent`, then only *request* a sync. Stop must never wait for the network.

**Sessions are split at local midnight** (`SessionSplitter`, explicit `ZoneId`, cumulative rounding so segment seconds sum exactly). One logical session can be several `study_sessions` rows sharing a `clientSessionId`.

**Everything is scoped to the signed-in account.** `StudyRepository` takes a `CurrentOwner` and a `CurrentDate`; every query filters by `ownerUid` and re-queries when the account or the calendar day changes (`scoped`/`scopedToday`). Signed out sees nothing. Rows with `ownerUid = ''` are legacy pre-account data: hidden from every account until the user explicitly claims (`claimLegacyData`) or discards them. Categories (including built-ins) are per account. `HomeViewModel` is activity-scoped and survives sign-out/sign-in, so per-account setup runs on each uid change.

**"Today" is a stream.** Use `CurrentDate`/`TimeSource` (not `LocalDate.now()` / `System.currentTimeMillis()`) in anything that depends on the day, so tests can control time and the UI rolls over at midnight. `PeriodKeys` holds locale-independent ISO week/month/day keys shared with Firestore.

**Leaderboard sync** (`data/remote`, `domain/sync`): Room is the source of truth; cloud totals are recomputed from it. `sync_state` (per account) holds a persisted `dirty` flag plus a one-time cloud offset and a one-shot `allowDecrease`. `SyncCoordinator` decides *when* (app start, foreground, connectivity, sign-in, after a session; bounded backoff, no WorkManager) and `LeaderboardSyncer` decides *what*, via the `LeaderboardGateway` interface (real impl: `FirestoreLeaderboardGateway`, one `WriteBatch` for the four periods). The protections are client-side guard rails, **not tamper-proof**; `firebase/firestore.rules` mirrors them. The rules (leaderboard + private cloud backup) were deployed to the production project `zenith-73ef5` on 2026-12-02 with the owner's approval; any further rules deploy or other production Firebase change needs explicit approval again. Firestore TTL is unavailable on Spark; `expireAt` is metadata only.

**Private cloud backup** (`data/remote/backup`, Part 6): sessions (including notes and soft-delete state), custom subjects and the daily goal are copied to `users/{uid}/sessions/{clientSessionId_segment}` and `users/{uid}/settings/main`, so progress survives Clear data and a new phone. Room stays the source of truth: a session row is dirty when `updatedAt > syncedAt` (every mutating DAO query sets `updatedAt`), and `BackupSyncer` uploads dirty rows in batches of 400. The first run per account per install *restores* (`sync_state.backupRestored`): last-write-wins merge by `updatedAt`, never overwrites newer local work, restored rows are clean. `CompositeSyncRunner` runs the backup first, then `LeaderboardSyncer`, which defers (`RESTORE_PENDING`) until the restore is done so the all-time baseline sees the restored history; a restore on an existing baseline subtracts the newly restored live seconds from `cloudOffsetSeconds`. `BackupGate` marks accounts whose restore the cloud refused so the leaderboard and the achievement-unlocked check are never held back by a broken backup. The unlock dialog waits for the restore (`UnlockGate`) so restored achievements are recorded silently. Rows are fitted to the cloud rules before upload (`BackupSanitizer`; unfixable rows leave the queue), nothing is written or restored while offline (the cloud library would queue duplicates), and the restore also needs an install marker in `noBackupFilesDir` (`RestoreMarker`) so a database brought by Android's own backup still merges the cloud copy. Every mutating DAO query sets `updatedAt = MAX(now, updatedAt+1, syncedAt+1)` so a clock that is behind cannot hide an edit. Everything private lives under `users/{uid}`, so account deletion (Part 1) is one delete. Cost: one write per session (backfill) and one read per session (restore), fine on Spark.

**Dependency injection / test seams.** Time, owner, date, network and the cloud are interfaces (`TimeSource`, `CurrentOwner`, `CurrentDate`, `NetworkMonitor`, `AuthGateway`, `LeaderboardGateway`, `LeaderboardReader`, `SessionBackupGateway`, `SyncScheduler`) bound in Hilt modules under `data/system` and `data/repository`; tests use fakes in `src/androidTest/.../testutil` or in-test private classes. The cloud bindings are per build: `src/live/java` (`LiveCloudModule`: Firebase Auth + Firestore gateways + the real `SyncRunner`) is added to the **debug and release** source sets in `app/build.gradle.kts`; the `demo` build type uses `src/demo` instead. Never move a Firebase binding back into `main` and never reference `src/demo` classes from `main`.

**Demo build (Part 7, screenshots only).** `assembleDemo` (same application id, debug key, emulator only) signs in a fixed fictional account (`DemoAccount`, uid `demo-user`), seeds about six months of generated history on first launch (`DemoHistory`, deterministic, run through the `StartupTask` multibinding in `ZenithApplication`), shows invented leaderboard rows built around the account's real local totals (`DemoLeaderboard`), syncs nothing (`SyncResult.NothingToSync`, offline gateways) and has Firebase Analytics collection off (`src/demo/AndroidManifest.xml`). The release and debug APKs must contain no demo classes (check the dex for `DemoSeeder`). "Clear data" reseeds it relative to today.

**Guided tour and month picker (Part 7).** `domain/onboarding/TourFlow` (7 steps on Home and Profile) + `ui/components/tour` (`LocalTour`, `Modifier.tourTarget`, `TourOverlay` in `MainActivity.SignedInApp`). It starts by itself only when `OnboardingStore.tourPending` is set, which only `OnboardingViewModel.finish()` does (a new install going through onboarding), and only after the goal sheet, the restore and any unlock dialog are out of the way; Profile -> "App tour" replays it. Analytics -> Month steps through months with `domain/stats/MonthWindow` (never after the current month or before the first session).

**Account deletion** (`data/remote/account`): sign in with Google again, delete cloud data, delete the Firebase user, then wipe only that account's data on the phone; any failure leaves everything as it was. Android Auto Backup is off (`allowBackup=false`).

**Room schema** (`AppDatabase`, version 7): exported to `app/schemas/` (committed; migration tests read `N.json`). Migrations live in `DatabaseModule.kt`. Any schema change needs an additive migration, a regenerated schema file and a `MigrationTest` case. Build once after changing entities so the new `N.json` exists before running connected tests. Version 6 added `study_sessions.deletedAt` (soft delete: every read filters `deletedAt IS NULL`) and `daily_goals`. Version 7 added `study_sessions.updatedAt`/`syncedAt` and `sync_state.backupRestored`/`settingsHash` (cloud backup).

**History, notes, goals.** Deleting a session is a soft delete with a short Undo; the leaderboard sync is requested only after the Undo window. Notes and goals are part of the private cloud backup (owner-only under `users/{uid}`), never public. Only totals reach the leaderboard. Goals are per account (`GoalRepository`, 5 to 720 min, default 60).

**UI (Part 3 redesign).** Fonts are Manrope (body) and Michroma (timer, monogram); tokens are in `ui/theme` (`Color`, `Type`, `Shape`, `Spacing`). No text style may be below 12 sp (`DesignTokensTest` enforces the theme; keep literals at 12 sp or more too). Screens that have logic take pure, unit-tested helpers from `domain/` (`DayReports`/`DayTimeline` for the Analytics Day tab, `AchievementLevel`/`AchievementSummary`, `Monogram`, `RankGap`/`BoardWindow`). Achievements are computed by `AchievementsProvider`, shared by the Achievements and Profile screens; the Achievements level is the only rank shown. Focus mode opens straight into landscape with no controls and closes on a double tap or Back; the timer keeps running.

**Session notification** (`StudyTimerService.buildNotification`). Android 8-15 get a custom RemoteViews card (`notification_session_*.xml`, in `DecoratedCustomViewStyle`); RemoteViews only allows a short list of view types (LinearLayout, TextView, ImageView, Chronometer, ...), a plain `<View>` crashes the app when a timer starts. Android 16+ gets the standard notification marked as promoted ongoing (`PromotedOngoing`, a status-bar chip) because a promoted notification may not use a custom view. There are no "session saved" notifications; an interrupted session is explained by a dialog on Home.

## Working rules for this repo

- Account isolation, duplicate-save prevention and clock handling are covered by tests; keep behaviour changes test-first and add a regression test.
- Do not stage or commit `.idea/*` (the owner's IDE files); stage by explicit path. Commits carry only the owner's name: no `Co-Authored-By` line. Ask before any commit, merge, rewrite or push. `documents/` (the part plans and `CHANGE-LOG.md`) and `firebase/node_modules` are gitignored; `documents/CHANGE-LOG.md` records what changed and why.
- Never run `connectedDebugAndroidTest` on the owner's own phone (it uninstalls the app and its data); use an emulator. `adb install -r` of a debug build is fine.
- Application ID is `com.vaibhavpandey.zenith` (approved 2026-12-03; the code namespace stays `com.example.zenith`). It is registered in Firebase project `zenith-73ef5`; `app/google-services.json` is untracked and holds that app's config. Each new signing key (upload key, Play App Signing key) must have its SHA-1/SHA-256 registered with `firebase apps:android:sha:create` or Google sign-in fails for that build.
- The exported-service/debug overlay trick (a temporary `app/src/debug/AndroidManifest.xml`) was only used for adb-driven checks and must not be left in the tree.
