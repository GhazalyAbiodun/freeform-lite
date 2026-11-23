# Freeform Archive Verification

Every APK below was built from the matching `code/` snapshot in this archive and checked with
`apksigner verify --min-sdk-version 21 --print-certs --verbose`. The certificate fingerprint printed by apksigner was
compared against `debug.jks` alias `freform`, and every `Freeform-vN.zip` was tested with `unzip -t`.

| Version | Package | Version code | Version name | Cert fingerprint match | v1 | v2 | v3 | ZIP test |
|---|---|---|---|---|---|---|---|---|
| v1 | `com.opencode.freeformlite` | `1` | `1.0` | PASS | PASS | PASS | PASS | PASS |
| v2 | `com.opencode.freeformlite` | `2` | `2.0` | PASS | PASS | PASS | PASS | PASS |
| v3 | `com.opencode.freeformlite` | `3` | `3.0` | PASS | PASS | PASS | PASS | PASS |
| v4 | `com.opencode.freeformlite` | `4` | `4.0` | PASS | PASS | PASS | PASS | PASS |
| v5 | `com.opencode.freeformlite` | `5` | `5.0` | PASS | PASS | PASS | PASS | PASS |
| v6 | `com.opencode.freeformlite` | `6` | `6.0` | PASS | PASS | PASS | PASS | PASS |
| v7 | `com.opencode.freeformlite` | `7` | `7.0` | PASS | PASS | PASS | PASS | PASS |
| v8 | `com.opencode.freeformlite` | `8` | `8.0` | PASS | PASS | PASS | PASS | PASS |
| v9 | `com.opencode.freeformlite` | `9` | `9.0` | PASS | PASS | PASS | PASS | PASS |
| v10 | `com.opencode.freeformlite` | `10` | `10.0` | PASS | PASS | PASS | PASS | PASS |
| v11 | `com.opencode.freeformlite` | `11` | `11.0` | PASS | PASS | PASS | PASS | PASS |
| v12 | `com.opencode.freeformlite` | `12` | `12.0` | PASS | PASS | PASS | PASS | PASS |
| v13 | `com.opencode.freeformlite` | `13` | `13.0` | PASS | PASS | PASS | PASS | PASS |
| v14 | `com.opencode.freeformlite` | `14` | `14.0` | PASS | PASS | PASS | PASS | PASS |
| v15 | `com.opencode.freeformlite` | `15` | `15.0` | PASS | PASS | PASS | PASS | PASS |
| v16 | `com.opencode.freeformlite` | `16` | `16.0` | PASS | PASS | PASS | PASS | PASS |

## Shared signing identity

- Keystore: `debug.jks`, alias `freform`, RSA 2048
- Certificate DN: `CN=Freeform Lite, OU=OpenCode, O=OpenCode, L=NA, ST=NA, C=NG`
- Certificate SHA-256: `A7:BD:89:16:DD:31:4B:09:A6:78:12:E4:6B:10:5C:AE:B4:CE:DA:B5:D0:15:A1:FC:27:70:1C:7B:50:0E:07:10`

All sixteen APKs carry that same certificate, so reinstalling between archive versions does not
produce a signature mismatch. Android still blocks a lower `versionCode` over a higher one;
see any `Freeform vN/certification/CERTIFICATION.md` for the uninstall-then-install command.

## Verification commands

```
apksigner verify --min-sdk-version 21 --print-certs --verbose apk/freeform-lite-vN.apk
keytool -list -v -keystore debug.jks -storepass android
unzip -t Freeform-vN.zip
aapt2 dump badging apk/freeform-lite-vN.apk
```
