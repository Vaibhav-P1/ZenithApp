<div align="center">

<img src="readme/banner.jpg" alt="Zenith: focus deeper, track every hour" width="100%" />

# Zenith: Study Timer

**A study timer for students who want to see where their hours go.**
Pick a subject, start the timer, and Zenith keeps counting while you study, even when you leave the app.

<a href="https://play.google.com/store/apps/details?id=com.vaibhavpandey.zenith"><img src="https://img.shields.io/badge/Get_it_on-Google_Play-414141?style=for-the-badge&logo=googleplay&logoColor=white" alt="Get it on Google Play" /></a>

<img src="https://img.shields.io/github/v/release/Vaibhav-P1/ZenithApp?style=flat-square&label=release&color=F5A623" alt="Latest release" />
<img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
<img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
<img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
<img src="https://img.shields.io/badge/Firebase-Auth_%2B_Firestore-FFCA28?style=flat-square&logo=firebase&logoColor=black" alt="Firebase" />

[Screenshots](#screenshots) · [Features](#features) · [How it works](#how-it-works) · [Tech stack](#tech-stack) · [Build](#building-from-source) · [Privacy](#privacy)

</div>

---

## Screenshots

<div align="center">
<img src="readme/01-timer.jpg" width="23%" alt="Timer" />
<img src="readme/02-day.jpg" width="23%" alt="Analytics: day" />
<img src="readme/03-week.jpg" width="23%" alt="Analytics: week" />
<img src="readme/04-month.jpg" width="23%" alt="Analytics: month" />
<br/><br/>
<img src="readme/05-leaderboard.jpg" width="23%" alt="Leaderboard" />
<img src="readme/06-achievements.jpg" width="23%" alt="Achievements" />
<img src="readme/07-profile.jpg" width="23%" alt="Profile" />
<img src="readme/08-share.jpg" width="23%" alt="Share card" />
</div>

<sub>Screenshots use the app's demo build with a fictional account and invented leaderboard names.</sub>

---

## Features

**A timer you can trust**
- Keeps counting in the background, with a live notification to pause or stop without opening the app
- Survives the app being closed or killed; if the phone restarts mid-session, the time up to then is saved
- Sessions that run past midnight are split correctly between the two days
- Focus mode: a clean, full-screen landscape clock with your goal progress (double-tap or Back to close)

**Plan and track**
- Subjects for everything you study, and a note on each session
- Full session history, with undo if you delete one by mistake
- A daily goal you choose, from 5 minutes to 12 hours
- Analytics by **day** (a timeline of your sessions), **week** (bars against your goal) and **month** (step back through earlier months), all split by subject

**Stay motivated**
- Streaks for the days you study
- 15 achievements and six levels, from Spark to Zenith
- A leaderboard for today, this week, this month and all time
- A progress card to share your day, week or month

**Your data**
- Google sign-in; your history, notes, subjects and goal are backed up privately and come back on a new phone
- Only your name and study totals appear on the leaderboard
- No ads; delete your account and all its data from inside the app

---

## How it works

A few design decisions that shape the code:

- **The running timer lives in the database, not in memory.** The active session is one Room row, and every start, pause, resume and stop is a single transaction. The foreground service only drives that row and shows the notification, so the timer survives process death. Elapsed time uses the monotonic clock; wall-clock time only places sessions on days.
- **Recovery is a pure, tested policy.** After process death, a reboot or the 12-hour cap, one function decides whether to resume the session or save it up to a given time.
- **Stopping never waits for the network.** A session is saved locally (duplicate-proof, safe under concurrency), and only then is a sync requested.
- **Room is the source of truth; the cloud follows.** Leaderboard totals are recomputed from local data, and a private backup under `users/{uid}` copies sessions, notes, subjects and the goal. On a new install the backup is merged back in (newest edit wins), so nothing newer on the phone is overwritten.
- **Everything is scoped to the signed-in account.** Every query filters by account, and switching accounts or crossing midnight re-runs it.
- **Time is injected.** "Now" and "today" come from interfaces, so tests control the clock and the UI rolls over at midnight.
- **Free Firebase plan.** No Cloud Functions or paid backend: sync timing, backoff and guard rails are on the client, mirrored by Firestore security rules (tested with the emulator).

---

## Tech stack

| Area | Used |
| :--- | :--- |
| Language | Kotlin 2.0 |
| UI | Jetpack Compose, Material 3, custom design tokens (Manrope, Michroma) |
| Architecture | MVVM, unidirectional data flow, pure domain helpers in `domain/` |
| Dependency injection | Hilt |
| Async | Coroutines, Flow / StateFlow |
| Local data | Room (schema version 7, with migration tests) |
| Cloud | Firebase Authentication (Google sign-in via Credential Manager), Cloud Firestore, Analytics |
| Background | Foreground service with a custom notification; promoted ongoing notification on Android 16 |
| Testing | JUnit unit tests, instrumented Room and repository tests, Firestore rules tests on the emulator |

Minimum Android 8.0 (API 26), target API 36.

---

## Building from source

Requirements: Android Studio, JDK 21, and your own Firebase project. The `google-services.json` file is not in this repository; add one for an Android app with the ID `com.vaibhavpandey.zenith`, or change the ID.

```bash
./gradlew :app:assembleDebug            # debug build
./gradlew :app:testDebugUnitTest        # unit tests
./gradlew :app:connectedDebugAndroidTest  # instrumented tests (emulator; uninstalls the app afterwards)
./gradlew :app:assembleDemo             # offline demo build with a fictional account (used for screenshots)
```

Firestore security-rule tests run on the local emulator:

```bash
cd firebase && npm install && npm test
```

Release builds read the signing key from an untracked `keystore.properties` (see `keystore.properties.example`).

---

## Privacy

- [Privacy policy](https://vaibhav-p1.github.io/ZenithApp/privacy.html)
- [Delete your account and data](https://vaibhav-p1.github.io/ZenithApp/delete-account.html)

---

## License

Copyright © 2026 Vaibhav Pandey. **All rights reserved.**

The source code is public to read, but it may not be copied, modified or redistributed without written permission.
