<p align="center">
  <img src="docs/logo.svg" width="88" alt="EduBuddy logo"/>
</p>

<h1 align="center">EduBuddy</h1>

<p align="center">
  Your semester, in order. A private, offline student planner for Android.<br/>
  Timetable · Attendance · Grades · Deadlines · Events · Money · Focus
</p>

<p align="center">
  <a href="https://github.com/sharmaram25/Edu-Buddy/releases/latest/download/EduBuddy.apk"><b>Download the APK</b></a>
  &nbsp;·&nbsp; <a href="CHANGELOG.md">What's new</a>
  &nbsp;·&nbsp; <a href="#building">Build it yourself</a>
</p>

<p align="center">
  <img src="docs/screenshots/04_today.png" width="200" alt="Today"/>
  <img src="docs/screenshots/05_schedule_timetable.png" width="200" alt="Timetable"/>
  <img src="docs/screenshots/07_tasks.png" width="200" alt="Tasks"/>
  <img src="docs/screenshots/08_money.png" width="200" alt="Money"/>
</p>
<p align="center">
  <img src="docs/screenshots/10_subjects.png" width="200" alt="Attendance"/>
  <img src="docs/screenshots/12_focus.png" width="200" alt="Focus timer"/>
  <img src="docs/screenshots/21_grades.png" width="200" alt="Grades and CGPA"/>
  <img src="docs/screenshots/16_today_dark.png" width="200" alt="Dark mode"/>
</p>

EduBuddy is built natively in Kotlin and Jetpack Compose. It needs no account and doesn't even request the internet permission, so everything stays on the phone.

## Download

**[Download EduBuddy.apk](https://github.com/sharmaram25/Edu-Buddy/releases/latest/download/EduBuddy.apk)** for Android 8.0 or newer (about 4 MB). The link always gives you the newest version.

1. Open the downloaded file on your phone.
2. If Android asks, allow your browser or file manager to install apps.
3. Tap **Install**.

**Updating from 1.1.0 or earlier** takes a one-time reinstall, because those builds were signed with a temporary key:

1. In the old app, open **Settings → Back up now** and save the file.
2. Uninstall EduBuddy and install the new APK.
3. On the welcome screen, tap **Restore from a backup** and pick the file.

Later updates install over the app as usual.

<details>
<summary>Check that the APK is genuine</summary>

Run `apksigner verify --print-certs EduBuddy.apk`. The certificate's SHA-256 digest should be:

```
9d392708d58363602eb6f13d777abf866b4a4927e65b21486042eed8298bea48
```

Each [release](../../releases) also lists the SHA-256 of its APK.
</details>

## Features

| | |
|---|---|
| **Today** | What's on now and next, with a live countdown. One-tap attendance after each class, tasks due soon, upcoming events and your budget at a glance. |
| **Timetable** | Weekly classes (lecture, lab, tutorial) with room, teacher and reminder. Add a class to several days at once, get clash warnings, and see free gaps between classes. |
| **Holidays & breaks** | Mark festival breaks, exam weeks or a single day off. Class reminders pause and attendance isn't asked for, while your timetable stays intact. |
| **Events** | Seminars, guest lectures, workshops and exams, with speaker, venue and reminder. |
| **Tasks** | Assignments, projects, exam prep and reading, with due time, priority, checklist and notes. Tasks can repeat daily, weekly or fortnightly. Grouped Overdue / Today / Tomorrow / Next 7 days / Later. Swipe to complete or delete, with Undo. Mark done or snooze from the notification. |
| **Attendance** | Per-subject percentage against your college's minimum (75% by default, per-subject overrides). Shows exactly how many classes you can miss, or how many you must attend to recover. |
| **Grades** | SGPA for each semester and your CGPA on the 10-point scale, weighted by credits. Enter course by course or a whole past semester at once, and see the average you need to reach a target. |
| **Money** | Expenses and income in ₹, a monthly budget with a daily allowance, a category breakdown, daily spending and CSV export. |
| **Focus** | A timer tracked per subject that keeps running when the app is closed. Shows daily and weekly totals and a streak. |
| **Search** | One search box for tasks, subjects, teachers, events, holidays and expenses. |
| **Reminders** | Classes, deadlines, events, focus end and an optional morning summary. Uses exact alarms when allowed and falls back gracefully when not. |
| **Widget** | Next classes and tasks due by tomorrow on your home screen. |
| **Shortcuts** | Long-press the app icon to add a task, add an expense or start a focus session. |
| **Privacy & data** | App lock (fingerprint, face or screen lock) that also hides the app in Recents, JSON backup and restore, and erase all data. Light, dark and system themes, plus optional Material You colours. |

## Design

EduBuddy uses an "Ink & Ember" identity: warm paper, near-black ink and a single ember accent reserved for *now*. The colours, type, motion rules and assets are documented in [docs/BRAND.md](docs/BRAND.md).

## Built with

| | |
|---|---|
| **Language & UI** | Kotlin 2.5, Jetpack Compose with Material 3, Navigation Compose, Glance for the widget |
| **Data** | Room (SQLite) with tested migrations, DataStore, kotlinx.serialization for backups |
| **System** | AlarmManager for reminders, BiometricPrompt for the app lock |
| **Build & tests** | Gradle 9.7, Android Gradle Plugin 9.5, JUnit, Robolectric, GitHub Actions |

Supports Android 8.0 (API 26) and up, and targets Android 16 (API 36).

## Building

Requirements: JDK 17 and the Android SDK. Gradle downloads the SDK platform (37.2) if it's missing and you've accepted the licences.

```bash
./gradlew assembleRelease      # → app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest    # unit, database and UI tests on Robolectric
```

The main test classes:

- **`AppFlowTest`** drives the real app from onboarding to dark mode: it seeds realistic data, opens each main screen, and adds a task and a grade through their editors. It saves the screenshots used above to `app/build/screenshots/`.
- **`DataLayerTest`** upgrades databases created by 1.0 and 1.1 and checks that their data survives. It also covers repeating tasks and snoozed reminders.
- **`AppLockFlowTest`** checks that recreating the activity, as rotation does, never unlocks the app.
- **`CoreLogicTest`** and **`PlannerLogicTest`** cover the money, attendance, grade, date and backup rules.

[CI](.github/workflows/android.yml) runs the tests, lint and a release build on every push.

### Signing

Release builds fall back to the debug key so they install for testing. To sign with your own key, copy `keystore.properties.example` to `keystore.properties` (git-ignored), point it at your keystore and build again. Android only accepts updates signed with the same key, so keep that keystore safe and backed up.

### Publishing a release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and add the changes to `CHANGELOG.md`.
2. Run `./gradlew assembleRelease` with your `keystore.properties` in place.
3. Rename the APK to `EduBuddy.apk` and publish it:

```bash
cp app/build/outputs/apk/release/app-release.apk EduBuddy.apk
gh release create vX.Y.Z EduBuddy.apk --title "EduBuddy X.Y.Z" --latest \
  --notes "SHA-256: $(sha256sum EduBuddy.apk | cut -d' ' -f1)"
```

Keep the filename `EduBuddy.apk`. The permanent download link depends on it.

## How it works

```
app/src/main/java/com/edubuddy/app/
  core/          Money, attendance and grade maths, time helpers (pure Kotlin, unit-tested)
  data/db/       Room entities, DAOs, database and migrations
  data/repo/     Repositories: the only writers; keep reminders and widget in sync
  data/prefs/    DataStore settings and persisted focus-timer state
  data/backup/   JSON backup/restore, CSV export
  domain/        Agenda building, repeating tasks, morning summary, focus controller, app lock
  reminders/     AlarmManager scheduling, notifications, receivers
  widget/        Glance home-screen widget
  ui/theme/      Colour, type and shape tokens
  ui/common/     Design-system components, forms, charts
  ui/feature/    One package per screen
```

Dependencies are wired by hand in `AppContainer` (`EduBuddyApp.kt`).

Design decisions worth knowing:

- **One owner for reminders.** `ReminderScheduler` is the only class that touches AlarmManager. Every write re-syncs that item's alarm under a stable request code, so edits replace alarms, deletes cancel them, and duplicates can't happen. All alarms are rebuilt on app start, reboot, update and clock or timezone changes.
- **Holidays are checked when a reminder fires**, so adding or removing a break never has to reshuffle alarms.
- **Time.** Deadlines and events are stored as instants. Weekly classes are stored as local day + minutes, so the timetable survives timezone and DST changes.
- **Money** is stored as integer paise, with Indian digit grouping (₹1,25,000) implemented explicitly.
- **Writes survive navigation.** They run on an app-level scope, so saving and leaving a screen immediately never loses data.
- **Nothing is uploaded.** The app is excluded from Android's cloud backup. Direct phone-to-phone transfer still works.
- **Backups** are versioned JSON, restored inside a single transaction: if anything is inconsistent, nothing changes. Older backups load in newer versions, and newer backups are rejected with a clear message.
- **Schema changes ship explicit migrations.** The Room schema is exported to `app/schemas`, and there's no destructive fallback.

## Licence

Plus Jakarta Sans is used under the SIL Open Font License 1.1.
