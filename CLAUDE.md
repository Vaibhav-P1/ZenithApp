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

**Leaderboard sync** (`data/remote`, `domain/sync`): Room is the source of truth; cloud totals are recomputed from it. `sync_state` (per account) holds a persisted `dirty` flag plus a one-time cloud offset and a one-shot `allowDecrease`. `SyncCoordinator` decides *when* (app start, foreground, connectivity, sign-in, after a session; bounded backoff, no WorkManager) and `LeaderboardSyncer` decides *what*, via the `LeaderboardGateway` interface (real impl: `FirestoreLeaderboardGateway`, one `WriteBatch` for the four periods). The protections are client-side guard rails, **not tamper-proof**; `firebase/firestore.rules` mirrors them. Rules are not deployed; deploying rules or changing production Firebase needs explicit approval. Firestore TTL is unavailable on Spark; `expireAt` is metadata only.

**Dependency injection / test seams.** Time, owner, date, network and the cloud are interfaces (`TimeSource`, `CurrentOwner`, `CurrentDate`, `NetworkMonitor`, `LeaderboardGateway`, `SyncScheduler`) bound in Hilt modules under `data/system` and `data/repository`; tests use fakes in `src/androidTest/.../testutil` or in-test private classes.

**Room schema** (`AppDatabase`, version 5): exported to `app/schemas/` (committed; migration tests read `N.json`). Migrations live in `DatabaseModule.kt`. Any schema change needs an additive migration, a regenerated schema file and a `MigrationTest` case. Build once after changing entities so the new `N.json` exists before running connected tests.

## Working rules for this repo

- Account isolation, duplicate-save prevention and clock handling are covered by tests; keep behaviour changes test-first and add a regression test.
- Do not stage or commit `.idea/*` (the owner's IDE files); stage by explicit path. `documents/` (audit, plans, change log) and `firebase/node_modules` are gitignored; `documents/part2-change-log.md` records what changed and why.
- Application ID `com.example.zenith` and the Firebase app registration are intentionally unchanged until the owner approves a permanent ID.
- The exported-service/debug overlay trick (a temporary `app/src/debug/AndroidManifest.xml`) was only used for adb-driven checks and must not be left in the tree.
