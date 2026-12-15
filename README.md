# StorageMaid

A native Android (Java, no Gradle, no libraries) storage cleaner, modelled on the feature list of SD Maid SE.
Built as a teaching specimen: small files, one idea per file, comments where the idea is not obvious.

## Features
| Screen | What it does |
|---|---|
| Leftovers | Finds folders in Android/data, obb and media whose app is no longer installed |
| Caches and junk | Empties other apps' external cache folders, thumbnails, .tmp/.temp files (.log/.bak listed but not ticked) |
| Duplicate files | Groups files by size, confirms with SHA-256, keeps the oldest copy |
| Storage analyzer | Totals by category plus the 50 biggest files |
| Apps | Installed apps by size; uninstall in a queue; long-press opens app settings |
| Compress photos | Re-saves JPEGs at quality 80, scales anything over 2560 px, fixes rotation, replaces the original only if smaller |
| Schedule | JobScheduler job (daily or weekly, optional "only while charging") that runs the cache clean |

## Build
Local or Termux: `./build.sh` (needs JDK 17 and the Android SDK build-tools; set `ANDROID_HOME`).
GitHub: push to `main`, or push a tag like `v1.0.0` for a release. Add secrets `KEYSTORE_B64`, `KEYSTORE_PASS`, `KEY_ALIAS` for a permanent signing key; without them a debug key is used.

## Known limits (honest list)
- Android 11+ blocks normal apps from other apps' Android/data and Android/obb, even with all-files access. Leftovers and per-app cache cleaning work fully on Android 10 and lower, partly on newer versions.
- Video compression is not implemented (see docs/EXERCISES.md).
- Schedule time is chosen by Android, not exact.
