# Freeform v14

- Working double-tap minimize.
- v12 (`getAppTasks`) and v13 (`makeTaskLaunchBehind`) could not hide an already-running freeform
  task, so the window stayed on screen. Those versions are left unchanged in the archive.
- Minimize now asks the app's AccessibilityService to perform the system HOME action, which reliably
  moves freeform tasks into the background. The app's service and floating bubbles keep running, and
  single-tapping a bubble restores that window.
- No other behavior changed; v7, v12 and v13 remain unchanged in this archive.

Signed with the same debug certificate as every other version in this archive.
