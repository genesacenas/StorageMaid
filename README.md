# StorageMaid

A native Android storage cleaner written in plain Java: no Gradle, no libraries, no IDE required. It is modelled on the feature list of SD Maid SE and built as a **teaching specimen**: small files, one idea per file, and every feature readable in one sitting.

Current version: **1.0.1**. Licensed GPL-3.0. Not affiliated with SD Maid SE.

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/dashboard.jpg" width="220"><br><b>Dashboard</b></td>
    <td align="center"><img src="docs/screenshots/leftovers.jpg" width="220"><br><b>Leftovers</b></td>
    <td align="center"><img src="docs/screenshots/caches.jpg" width="220"><br><b>Caches and junk</b></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/analyzer.jpg" width="220"><br><b>Storage analyzer</b></td>
    <td align="center"><img src="docs/screenshots/compress.jpg" width="220"><br><b>Compress photos</b></td>
    <td align="center"><img src="docs/screenshots/schedule.jpg" width="220"><br><b>Schedule</b></td>
  </tr>
</table>

## Features

| Screen | What it does |
|---|---|
| Leftovers | Finds folders in Android/data, obb and media whose app is no longer installed |
| Caches and junk | Empties cache folders and thumbnails, removes .tmp and .temp files; .log and .bak files are listed but not ticked |
| Duplicate files | Groups files by size, confirms with SHA-256, keeps the oldest copy |
| Storage analyzer | Totals by category plus the 50 biggest files |
| Apps | Installed apps by size; uninstall needs a fingerprint approval first |
| Compress photos | Re-saves JPEGs at quality 80, scales anything over 2560 px, fixes rotation, replaces the original only if the result is smaller |
| Schedule | Background job (daily or weekly, optionally only while charging) that runs the cache clean |

## How the specimen is organised

Think of it as building blocks, each taking an input and producing an output:

1. **Util and ScanItem**: the smallest pieces. Size formatting, safe delete, one row of a result list.
2. **Scanners**: the engine. Input is a folder or the package list, output is a list of ScanItem. No UI code at all.
3. **BaseListActivity**: one screen template: scan, tick, confirm, act, rescan. Six screens are tiny children of it.
4. **Biometrics**: a reusable fingerprint gate, used before uninstalling.
5. **MainActivity, ScheduleActivity, CleanJobService**: dashboard, settings and the background job.

Reading order and exercises are in `docs/EXERCISES.md`.

## Build

Local or Termux: run `./build.sh` (needs JDK 17 and the Android SDK build-tools; set `ANDROID_HOME`).

GitHub: push to `main` for a build artifact, or push a tag such as `v1.0.2` for a signed release. Add the secrets `KEYSTORE_B64`, `KEYSTORE_PASS` and `KEY_ALIAS` for a permanent signing key; without them a debug key is used.

## Known limits

- Android 11 and newer blocks normal apps from other apps' Android/data and Android/obb, even with all-files access. Leftovers and per-app cache cleaning are therefore partial on newer phones.
- Video compression is not implemented yet (exercise 3 in the study guide).
- The schedule time of day is chosen by Android, not exact.
- Biometric approval accepts strong biometrics only (usually fingerprint); there is no PIN fallback.
