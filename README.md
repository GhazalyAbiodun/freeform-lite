# Freeform Lite

A small Android app that opens apps in floating windows, with a bubble on screen that brings them back when you minimize them.

**v16 is the final release.** No newer version is planned.

## Download the app

**[Download Freeform Lite v16 (APK)](https://github.com/GhazalyAbiodun/freeform-lite/releases/download/v16/freeform-lite-v16.apk)**

That link always points to the final version. The file installs directly on an Android phone — no computer or technical steps needed.

## Install in 3 steps

1. On your phone, open the download link above and let the APK download.
2. Open the downloaded `freeform-lite-v16.apk`. If Android warns about "unknown sources" or "untrusted app", choose **Settings** / **Allow** for your browser or file manager, then open the file again.
3. Tap **Install**, then open the app and allow the two permissions it asks for:
   - **Display over other apps** — needed to draw the bubble on screen.
   - **Accessibility → Freeform Accessibility** — needed for double-tap. If the app opens Android Settings, switch the service on and come back.

## How to use it

- Open an app in a floating window.
- **Tap the bubble once** to bring the window back.
- **Double-tap the bubble** to hide just that window and return to the app underneath. The bubble stays on screen and the service keeps running.

## Which version should I use?

Use **v16**. Everything older is kept here for reference and testing.

| Version | What it added or changed |
| --- | --- |
| v1–v6 | Early reconstructed snapshots; v6 is the baseline without always-on-top |
| v7 | Freeform window launching |
| v12 | Double-tap minimizes the window |
| v13 | Uses the public behind-launch path for any app |
| v14 | Accessibility HOME action hides the window |
| v15 | Reliable double-tap detection using event timestamps |
| **v16 (final)** | Double-tap performs the real "-" function: hides only that window and returns to the underlying app |

## For technical users

- `INDEX.md` — full version history and notes on the reconstructed early snapshots.
- `VERIFICATION.md` — signing certificate, APK and ZIP verification for every version.
- `ARCHIVE.md` — the original archive README, kept exactly as it was.
- Each `Freeform vN/` folder contains `code/` (rebuildable source), `apk/` (signed APK), `certification/` (certificate and verification output), `whats-new.md`, and a portable ZIP of the whole version.

All APKs share one debug signing certificate, so switching versions does not cause a signature conflict. Android will still refuse to install an older version number over a newer one; uninstall the app first in that case.

## Requirements

Android 7.0 (API 24) or newer. Built targeting API 28.
