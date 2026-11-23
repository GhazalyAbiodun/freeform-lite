# Freeform Lite — complete version collection (v1–v16)

This folder contains one subfolder per version, from **Freeform v1** up to **Freeform v16**
(the latest / final version). Every subfolder has the same layout:

```
Freeform vN/
  Freeform-vN.zip        <- portable ZIP of this whole version folder
  whats-new.md           <- what changed in this version
  code/                  <- complete rebuildable source (includes framework-res.apk + debug.jks)
  apk/                   <- signed, verified APK for this version
  certification/         <- certificate, fingerprint, apksigner output, install notes
```

## Validity / signing

- Every APK is signed with the **same** debug certificate (`debug.jks`, alias `freform`,
  RSA 2048). There is no signature mismatch between versions.
- Certificate SHA-256: `A7:BD:89:16:DD:31:4B:09:A6:78:12:E4:6B:10:5C:AE:B4:CE:DA:B5:D0:15:A1:FC:27:70:1C:7B:50:0E:07:10`
- Every APK was verified with `apksigner verify --min-sdk-version 21 --print-certs --verbose`
  (v1, v2 and v3 schemes all pass) and every ZIP with `unzip -t`.
- See `VERIFICATION.md` for the full table and any `certification/CERTIFICATION.md` for per-APK proof.

## Installing an older APK later

Android refuses to install a **lower** `versionCode` over a higher one. This is a version-number
rule, **not** a signature problem — all versions share one certificate. If an older APK will not
install, uninstall the currently installed app first:

```
adb uninstall com.opencode.freeformlite
adb install -r "Freeform vN/apk/freeform-lite-vN.apk"
```

## Notes

- **v16 is the final version.** Double-tapping an app bubble performs the floating window's "-"
  function: it hides only that freeform window and returns to the underlying app, while the service
  and all bubbles keep running. Single-tap restores it.
- Historical binaries for v1–v6 were not preserved, so those early snapshots were reconstructed
  from source. They are buildable and signed identically to the rest; see `INDEX.md` for the
  per-version history.
- For the double-tap feature to work, the Freeform Accessibility service must be enabled in
  Android Settings -> Accessibility. The app opens the settings screen when you first launch it.
