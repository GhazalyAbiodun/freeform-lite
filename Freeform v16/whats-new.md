# Freeform v16

- Double-tap now performs the actual "-" function of the floating window: it hides that freeform
  window and returns you to the underlying app (the app that was on screen before the bubble was
  opened). The service and all bubbles keep running; a single tap brings the window back.
- Root cause of the earlier wrong behaviour: the freeform windows were launched with
  `android.activity.alwaysOnTop=true`, which keeps them above every other task. That made the ROM's
  caption "Minimise" button a no-op and meant a HOME action dropped you on the launcher instead of
  the underlying app. v16 launches freeform windows with `alwaysOnTop=false` and, on double-tap,
  brings the last non-freeform foreground app to the front — the window is pushed behind it, exactly
  like the "-" button does.
- The v15 double-tap timing fix (MotionEvent timestamps, 500 ms threshold) is retained.
- v7, v12, v13, v14 and v15 remain unchanged in this archive.

Signed with the same debug certificate as every other version in this archive.
