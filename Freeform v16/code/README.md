# Freeform v16 source

Build with Termux packages `aapt2`, `javac`, `dx`, `apksigner`, `keytool`, and `zip`:

```
cd code
bash build.sh
```

`framework-res.apk` and `debug.jks` are included here so this snapshot rebuilds standalone.
The signed APK is also in `../apk/`, and the matching public certificate plus verification
output are in `../certification/`.
