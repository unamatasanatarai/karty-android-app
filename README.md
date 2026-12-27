# Karty

A minimal Android app for loyalty cards. Keep photos of your cards, barcodes and QR codes in a folder,
and show them full screen at the till so they scan first time.

No account, no database, no internet permission: your images live in a normal folder you choose.

## Install

Download `Karty-x.y.z.apk` from the [latest release](../../releases/latest) on your phone and open it.
Android will ask you to allow installs from your browser or file manager the first time.
Requires Android 8.0 or newer.

## Use

- **First launch:** choose a folder, for example create `Pictures/Karty`. Every image directly in it is a
  card, including ones you copy in with a file manager or from a computer. The folder icon switches folders.
- **Add:** **+** copies images from your files into the folder; the camera button takes a photo into it.
- **Show:** tap a card. It opens full screen on white with at least 10% white margin on every side
  (the quiet zone barcode scanners need), maximum brightness and the screen kept on.
  Pinch to zoom, drag to move, tap or press back to close.
- **Rename / delete:** long-press a card. Both act on the image file itself; the folder is the only
  source of truth.

## Build

Requires JDK 17+ and the Android SDK (`ANDROID_HOME` set). Gradle comes with the wrapper.

```bash
./gradlew assembleDebug            # app/build/outputs/apk/debug/app-debug.apk
./gradlew test                     # unit tests
./gradlew installDebug             # install on a connected phone or emulator
./gradlew connectedAndroidTest     # UI tests on a device
```

Some phones (e.g. Xiaomi/POCO without a Mi account) block installs over USB. Copy the APK instead and
open it on the phone: `adb push app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/Karty.apk`.

## Release

Push a version tag; GitHub Actions builds, tests and signs the APK and publishes a release:

```bash
git tag v1.2.3 && git push origin v1.2.3
```

The version name comes from the tag and the version code is `major*10000 + minor*100 + patch`.
Signing uses the repository secrets `KEYSTORE_BASE64` (the base64-encoded `.jks`, alias `karty`) and
`KEYSTORE_PASSWORD`. To build a signed release locally, export `KARTY_KEYSTORE` (path to the `.jks`)
and `KARTY_KEYSTORE_PASSWORD`, then run `./gradlew assembleRelease`.
