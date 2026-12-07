# Orbit

![Version](https://img.shields.io/badge/version-0.5.0-5B4DC7)
![Phase](https://img.shields.io/badge/phase-5_of_6-orange)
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

### Money
- Record **income** and **expenses** by hand: amount, category, place (or where income came from), date and a reason.
- Built-in categories (groceries, eating out, transport, rent and bills, leisure...) plus your own, each with a colour.
- **Repeat every month** for things like rent or a salary: they are added again on the same day each month.
- **Savings** shown two ways: what you actually saved this month, and what you are expected to have saved at the end
  of the month if you spend like in recent months. Also your average monthly savings.
- Spending by category for each month.
- **Compare months**: income and expenses of the last 6 months as a chart, and any two months side by side,
  category by category.
- Currency of your choice (euro by default).

### Diary
- One entry per day: how the day went (5 moods), what you write and photos.
- Search through all entries; days with an entry show in the calendar.
- **Fingerprint lock** (or the phone's screen lock): asked when you open the diary, and again after the app has
  been in the background for a minute. Turning the lock off also needs your fingerprint.

### Gym
- **Exercises** with name, category (strength, cardio, core, flexibility, mobility, other), intensity,
  objective, description, material needed, sets, reps and rest time.
- **Weight tracking** for exercises that use weight: the kilos of each set are saved, and the next
  workout starts from the last weight you used.
- **Workout timer**: start an exercise, start a set (the set timer runs), tap *Finish set* and the
  rest countdown starts by itself. When the rest is over the phone vibrates and beeps, and a
  notification tells you even with the screen off. Add 15 s or skip the rest when you want.
- **Routines**: a list of exercises in order, started with one tap and done set by set.
- **History** of every workout (sets, time, kilos lifted), recent sets and a chart of the best
  weight per workout for each exercise. Workouts also show in the calendar, and Home shows the one
  in progress.

### Studies
- **Subjects** with a colour and notes (teacher, room...), and **courses** inside each subject with
  their own colour (the subject's by default).
- **Documents** on a subject or on a course: PDFs, Word or slides, images, anything. They are copied
  into the app, so they keep working if you move or delete the original, and they are included in
  backups.
- Tap a document to open it in the phone's own viewer, or share, rename or delete it from its menu.

### Health
- **Today**: water with a goal (+ / − one glass), mood and energy from 1 to 5, and symptoms
  (cramps, headache, bloating, tiredness...).
- **Menstrual cycle**: mark period days and flow on a month calendar. Orbit works out your average
  cycle and period length and predicts the next period, the fertile window and ovulation. Predicted
  days also show in the main calendar. Predictions are estimates, not medical or contraceptive advice.
- **Sleep**: read from **Health Connect** (for example from a Mi Band through Mi Fitness), or
  logged by hand with a quality score. Chart of the last 14 nights.
- **Activity**: steps and heart rate from Health Connect, when another app writes them there.
- **Weight** log with a chart.
- **Medication**: name, dose and times of day, with an exact-time reminder for each dose and a
  *Mark as taken* button in the notification.
- Health Connect access is **read-only** (sleep, steps, heart rate) and you choose what to allow.
  Nothing is written back or sent anywhere. Home shows water, the cycle and doses left today.

### Backup
- **Create backup** saves all data, settings and diary photos to one `.zip` file wherever you choose.
  The file is not encrypted, so keep it somewhere private.
- **Restore backup** replaces everything with a backup file and restarts the app.

### Settings
- Light, dark or system theme, and optionally your wallpaper's colours (Android 12 and later).

## Roadmap

| Phase | Sections | Status |
|---|---|---|
| 1 | Calendar, tags, events with evaluation, to-dos, reminders, backup | ✅ done (v0.1.0) |
| 2 | Money (income, expenses, savings, month comparison), diary with fingerprint lock | ✅ done (v0.2.0) |
| 3 | Gym: exercises, weights, set and rest timers, routines, history | ✅ done (v0.3.0) |
| 4 | Studies: subjects, courses, documents, colours | ✅ done (v0.4.0) |
| 5 | Health: cycle, sleep from Health Connect (Mi Fitness), steps, water, mood, weight, medication | ✅ done (v0.5.0) |
| 6 | ChatGPT assistant | on hold |

## Known issues

To fix once all phases are done:

- **Back animation looks wrong when more than one screen deep** (for example More → Money → Compare,
  then back). Reported on 2026-12-07.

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
| `app/src/main/java/com/orbit/app/gym` | Workout engine, timer service and rest alarm |
| `app/src/main/java/com/orbit/app/health` | Health Connect reader, medication reminders, privacy screen |
| `app/src/main/java/com/orbit/app/ui` | Screens: home, calendar, event editor, to-dos, tags, money, diary, gym, studies, health, settings |
| `app/src/main/res/values-es` | Spanish (Spain) text |
| `app/schemas` | Database schema history, used for migrations |

Built with Kotlin, Jetpack Compose, Material 3 (1.5, Expressive), Room, Navigation, AndroidX Biometric and Health Connect.

## License

Apache License 2.0: see [LICENSE](LICENSE).
