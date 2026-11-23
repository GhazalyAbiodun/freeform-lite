# Freeform v9

- Everything from v8.
- Added `ACTION_RESTORE_UNDERLYING`.
- Accessibility service now polls `getWindows()` every 1000 ms.
- If the converted underlying app disappears, the service re-launches it.
- Added a 1500 ms restore cooldown.
- No persistence of the underlying-app identity across service recreation.

Clean build: no debug log statements.
