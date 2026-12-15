# Study guide

## Reading order
1. `Util`, `ScanItem` - the two tiny building blocks (like BASIC lines).
2. `Scanners` - input: a folder or the package list. Output: a list of `ScanItem`. No UI at all.
3. `BaseListActivity` - one screen template: scan, tick, act. The six list screens are 10-line children of it.
4. `MainActivity`, `ScheduleActivity`, `CleanJobService` - dashboard, settings, background job.

## Blocks
1. Permission gate -> 2. Scan (background thread) -> 3. List + ticks -> 4. Confirm dialog -> 5. Action (background thread) -> 6. Rescan.

## Exercises
1. Add a "Large old files" screen (child of BaseListActivity, one new method in Scanners).
2. Let the user choose the photo quality (60/70/80/90) on the Compress screen.
3. Add video compression: MediaExtractor -> MediaCodec decoder -> MediaCodec encoder (lower bitrate) -> MediaMuxer.
4. Add an "Ignore list" saved in SharedPreferences so chosen folders are never listed.
5. Show a notification with the freed space after a scheduled run.
6. Move SHA-256 hashing to a cheaper first pass (hash only the first 64 KB) and compare timings.
