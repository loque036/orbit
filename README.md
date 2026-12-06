# Orbit

![Version](https://img.shields.io/badge/version-0.1.0-5B4DC7)
![Phase](https://img.shields.io/badge/phase-1_of_6-orange)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF)
![License](https://img.shields.io/badge/license-Apache_2.0-blue)

A personal Android app that puts my calendar, to-dos, studies, gym, health, diary and money in one
place. Material 3 Expressive design with light and dark mode. Everything stays on the phone: no
account, no cloud, no internet permission. It is installed as an APK, not from the Play Store.

The app is in English, and switches to **Spanish (Spain)** by itself when the phone is set to Spanish.

> **Made by an AI.** The code, resources and docs in this repository were written by **Claude**
> (Anthropic's AI model, working through Claude Code). [@loque036](https://github.com/loque036)
> owns the project, decided what the app should do and how it should look, and tests every build
> on a real phone. Review the code before you rely on it, as you would any other personal project.

## What it does

### Calendar
- Month, week and day views; swipe between months, weeks or days. Weeks start on the day your
  language uses (Monday in Spain).
- **Tags** with colours (18 to choose from). An event can have several tags; its first tag's colour
  shows in the month dots and the week and day blocks.
- **Events** with title, date, all day or start and end time, tags, description and a reminder
  (at the start, or 5 minutes to 1 day before).
- **Evaluation**: turn on "Evaluate this event" to give it a score out of 10 and write notes about it.
  The score shows next to the event.
- To-dos with a date show in the calendar too, and can be ticked off there.

### To-do list
- Pending and completed lists. Pending ones are grouped into overdue, today, upcoming and no date.
- Optional date and time, with a reminder at that time.

### Home
- Today's events, pending to-dos and the next 7 days at a glance, plus a button to add an event or
  a to-do.

### Notifications
- Reminders fire at the exact minute, also with the screen off, and come back after a restart or a
  time zone change. Tapping one opens the event or the to-do list.

### Backup
- **Create backup** saves all data and settings to one `.zip` file wherever you choose.
- **Restore backup** replaces everything with a backup file and restarts the app.

### Settings
- Light, dark or system theme, and optionally your wallpaper's colours (Android 12 and later).

## Roadmap

| Phase | Sections | Status |
|---|---|---|
| 1 | Calendar, tags, events with evaluation, to-dos, reminders, backup | ✅ done (v0.1.0) |
| 2 | Money (income, expenses, savings, month comparison), diary with fingerprint lock | next |
| 3 | Gym: exercises, weights, set and rest timers, routines, history | planned |
| 4 | Studies: subjects, courses, documents, colours | planned |
| 5 | Health: cycle, sleep from Health Connect (Mi Fitness), steps, water, mood, weight, medication | planned |
| 6 | ChatGPT assistant | on hold |

## Install

Download `Orbit-<version>.apk` from [Releases](../../releases), open it on the phone and allow
installing from that app when Android asks. A newer APK installs over the old one and keeps your
data, as long as both are signed with the same key.

## Build

Needs JDK 17 and the Android SDK with platform 37.1.

```
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`.

The release signing key is **not** in this repository. To sign, put these in
`~/.gradle/gradle.properties`:

```
ORBIT_KEYSTORE=/path/to/orbit-release.jks
ORBIT_STORE_PASSWORD=...
ORBIT_KEY_PASSWORD=...
```

Without them the release APK is built unsigned.

## Project layout

| Path | What it is |
|---|---|
| `app/src/main/java/com/orbit/app/data` | Room database, tables, repository, settings |
| `app/src/main/java/com/orbit/app/notify` | Reminder scheduling and notifications |
| `app/src/main/java/com/orbit/app/backup` | Backup and restore |
| `app/src/main/java/com/orbit/app/ui` | Screens: home, calendar, event editor, to-dos, tags, settings |
| `app/src/main/res/values-es` | Spanish (Spain) text |
| `app/schemas` | Database schema history, used for migrations |

Built with Kotlin, Jetpack Compose, Material 3 (1.5, Expressive), Room and Navigation.

## License

Apache License 2.0: see [LICENSE](LICENSE).
