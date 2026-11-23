# Freeform Version Archive

Each subfolder contains one version of the Freeform Lite project:

- `whats-new.md` — what changed in that version
- `code/` — complete re-buildable source snapshot
- `apk/` — signed APK
- `certification/` — public certificate, keystore, fingerprint, and verification output
- `Freeform-vN.zip` — portable ZIP of that version folder

All APKs are signed with the same debug certificate (`debug.jks`, alias `freform`).
See any `certification/CERTIFICATION.md` for fingerprints and install notes.
`VERIFICATION.md` at this root records the signature, certificate, and ZIP checks for every version.

> Note: v1–v6 are reconstructed early snapshots (original historical binaries were not kept on disk).
> They were regenerated from source, are fully buildable, and are signed with the same certificate as
> every other version. v1→v5 progressively add the freeform launch keys and the event-only
> Accessibility tracking; v6 is the no-always-on-top baseline that v7 builds on.
>
> v12 is based exactly on v7 with one addition: double-tapping a bubble minimizes that window.
> v13 fixes v12's minimize by using the public behind-launch path for any app.
> v14 fixes minimize again using the AccessibilityService HOME action, which actually hides the window.
> v15 fixes the double-tap detection itself (event timestamps) so the gesture is reliably recognised.
> v16 makes double-tap do the real "-" function: hide the floating window and return to the underlying
> app (freeform windows are no longer forced always-on-top).
> v7, v12, v13, v14 and v15 remain unchanged.
