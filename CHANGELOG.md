# Changelog

## 1.2.0

**Updating from 1.1.0 or earlier needs a one-time reinstall.** Those builds were signed with a temporary key. Open Settings → Back up now, uninstall, install this version, then restore the backup. Later updates install normally.

### New
- **Grades & CGPA.** SGPA per semester and CGPA on the 10-point scale, weighted by credits. Add courses one by one or a whole past semester in one entry, and see the average you need to reach a target.
- **Repeating tasks.** Daily, weekly or every two weeks. Completing one creates the next with a fresh checklist, and Undo takes it back.
- **App shortcuts.** Long-press the icon for New task, Add expense or Start focus.
- With app lock on, EduBuddy's contents are hidden in the recent apps screen.

### Fixed
- **App lock could be bypassed** by rotating the phone on the lock screen, or by reopening the app from Recents after Android had closed it.
- **EduBuddy's data was included in Android's cloud backup**, although the app says nothing is uploaded. It's now excluded. Copying directly to a new phone still works.
- A snoozed task reminder was lost if the app restarted before it fired.
- Restoring a damaged backup could make the app crash every time it opened. Such files are now rejected and your data is left alone.
- After opening a notification, rotating the phone jumped back to that notification's screen.
- The widget could say "Tomorrow" above a message about today, and showed old data after a restore or erase.

### Technical
- Gradle 9.7, Android Gradle Plugin 9.5, Kotlin 2.5, Compose 1.13, Room 2.8. Targets Android 16.
- Database v3 with an explicit migration, tested from every earlier version.
- Signed with a permanent release key.

## 1.1.0

### New
- **Holidays & breaks.** Mark a day or a date range (festival break, exam week) as no-class. Class reminders are skipped, Today and the widget show the break, and attendance isn't asked for. Included in backups.
- **Search.** One search across tasks, subjects, teachers, events, holidays and expenses, with matches highlighted.
- New brand: Ink & Ember palette, new logo and app icon, notification icon and splash screen.

### Redesigned
- Every screen reworked around a calmer, monochrome layout: solid hero cards, hairline cards, neutral icons, underline tabs, tabular figures for times and money.
- Today: greeting header with search, "now / next" hero with live progress, classes and tasks grouped in single cards.
- Schedule: week strip with today marker, timeline-style class list, holiday banners.
- Focus: watch-face timer.
- Press feedback on cards and buttons, haptics when marking attendance or completing a task, animated checkboxes.

### Fixed
- Crash when tapping **Allow** for notifications during onboarding (also affected backup, restore and CSV export): the app was linking an outdated Fragment library.
- Possible crash with app lock on Android 8.x.
- Restoring a backup could crash if the chosen file became unreadable.
- File pickers no longer crash on devices without a document provider.
- Denying the notification prompt once no longer throws you into system settings.

### Technical
- Database v2 with an explicit migration (no data loss on update).
- Optional release signing via `keystore.properties`.
- GitHub Actions workflow running tests and building the APK.

## 1.0.0
- First release: timetable, attendance, tasks, events, money, focus timer, reminders, widget, app lock, backup & restore.
