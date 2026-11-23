# Freeform v15

- Working double-tap minimize (final fix).
- Root cause of the earlier failures: the first tap runs `bringToFront()`, which blocks the main
  thread for ~500 ms, so the second tap was processed outside the 350 ms window and the gesture was
  never recognised. v15 measures the gap from the MotionEvent timestamps instead, so a normal quick
  double-tap is detected reliably; the window is then hidden through the AccessibilityService HOME
  action introduced in v14.
- Single tap, drag, and all other behaviour are unchanged.
- v7, v12, v13 and v14 remain unchanged in this archive.

Signed with the same debug certificate as every other version in this archive.
