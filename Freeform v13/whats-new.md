# Freeform v13

- Fix for v12's double-tap minimize.
- `getAppTasks()` only sees this app's own tasks, so v12 could not find the target app task and did nothing.
- Minimize now uses the public `ActivityOptions.makeTaskLaunchBehind()` path directly for any app.
- No other behavior changed; v12 and v7 remain unchanged in this archive.

Signed with the same debug certificate as every other version in this archive.
