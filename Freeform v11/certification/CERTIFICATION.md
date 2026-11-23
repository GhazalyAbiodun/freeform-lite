# APK Certification — Freeform v11

- Package: `com.opencode.freeformlite`
- Version code: `11`
- Version name: `11.0`
- Signed with: `debug.jks`, alias `freform`, RSA 2048, validity 10000 days
- Keystore password / key password: `android` / `android` (self-signed debug key used by this project)
- Certificate SHA-256 fingerprint (keystore): `A7:BD:89:16:DD:31:4B:09:A6:78:12:E4:6B:10:5C:AE:B4:CE:DA:B5:D0:15:A1:FC:27:70:1C:7B:50:0E:07:10`
- Certificate SHA-256 fingerprint (APK): `a7bd8916dd314b09a67812e46b105caeb4cedab5d015a1fc27701c7b500e0710`
- Fingerprint match: `PASS`
- Signature schemes verified: v1=`true`, v2=`true`, v3=`true`
  (checked with `--min-sdk-version 21` so v1 is exercised; manifest `minSdkVersion` remains 24)
- v3.1/v3.2/v4 are intentionally unused: they require key rotation or an incremental-install sidecar and are not needed for APK validity.
- APK SHA-256: `4a4966b8e62731efa61970439432bd4e2d33fd43765fb652ee0be91d7a721b28`

## Verification output

```
Verifies
Verified using v1 scheme (JAR signing): true
Verified using v2 scheme (APK Signature Scheme v2): true
Verified using v3 scheme (APK Signature Scheme v3): true
Verified using v3.1 scheme (APK Signature Scheme v3.1): false
Verified using v3.2 scheme (APK Signature Scheme v3.2): false
Verified using v4 scheme (APK Signature Scheme v4): false
Verified for SourceStamp: false
Number of signers: 1
V3.0 Signer: certificate DN: CN=Freeform Lite, OU=OpenCode, O=OpenCode, L=NA, ST=NA, C=NG
V3.0 Signer: certificate SHA-256 digest: a7bd8916dd314b09a67812e46b105caeb4cedab5d015a1fc27701c7b500e0710
V3.0 Signer: certificate SHA-1 digest: 6d48b5b6a8f33352a26f6ba3453b4c4ee67ce397
V3.0 Signer: certificate MD5 digest: 86d623ee7b9102a43a91b43545e5d588
V3.0 Signer: key algorithm: RSA
V3.0 Signer: key size (bits): 2048
V3.0 Signer: public key SHA-256 digest: 997e9c21a89f6481dd5a6e21cb326518e33689db1481fc879f365ff7ccbcaed9
V3.0 Signer: public key SHA-1 digest: bdc83917b7d964e5429e44ebc3a44dd4220c7a85
V3.0 Signer: public key MD5 digest: f9f4d4cd2a7d3ab42db14d3d9303a70f
```

## Install note

All versions in this archive are signed with the **same** certificate, so there is no signature mismatch
between them. Android still refuses to install a **lower** `versionCode` over a higher one
(`INSTALL_FAILED_VERSION_DOWNGRADE`). To install an older version later, uninstall the current app first:

```
adb uninstall com.opencode.freeformlite
adb install -r apk/freeform-lite-v11.apk
```
