# Freeform v8

- Removed `android.activity.alwaysOnTop=true`.
- Converted the foreground/underlying app into a large freeform window.
- Added behind-launch support using `ActivityOptions.makeTaskLaunchBehind()` and `android.activity.avoidMoveToFront`.
- Explicit freeform windowing mode and launch bounds retained.
- No auto-restore watchdog.

Known behaviour: system “−” could collapse the converted underlying app too.
