# Cutout Bar

A tiny stock-Android overlay app that paints an opaque black bar over the camera cutout,
replacing the removed Developer Options → Display cutout → Hide feature.
No root, no Shizuku, no Gradle, no third-party dependencies.

- Full-width bar over the cutout edge (top in portrait, side strip in landscape)
- **Adjustable bar height** — slider + exact dp field in the app (16–160 dp), persisted across
  reboots; untouched = auto (device's own cutout safe inset)
- Status bar icons stay visible on top of the bar
- One-tap on/off, persistent notification with a **Turn off** action, restored after reboot
- Purely visual: apps still think the screen is full size

## Requirements to run

- Android 12+ (API 31+) with a display cutout (notch / punch-hole) — tested on Pixel 10;
  works on any phone that exposes `DisplayCutout` safe insets.
- The app needs the **Display over other apps** overlay permission (granted once in Settings).

## Requirements to build

- Android SDK platform 36 and build-tools 36.0.0 under `~/Android/Sdk` (or `ANDROID_HOME`)
  - `sdkmanager "platforms;android-36" "build-tools;36.0.0"`
- `javac` 11+ (the build uses `~/Android/jdk/bin` if present)
- `adb` for install

## Build & install

```bash
cd cutout-bar
./build.sh          # -> build/cutoutbar.apk (signed debug APK)
adb install -r build/cutoutbar.apk
```

## Install from GitHub Releases

Each release tag (e.g. `v1.0`, `v1.1`) publishes a signed `cutoutbar.apk` asset:

1. Go to the **Releases** section on the repo page.
2. Download `cutoutbar.apk` from the latest release.
3. Install on your phone
4. Grant **Display over other apps** permission when prompted, then open the app.

Versions are auto-stamped from the git tag (`build.sh` reads `git describe --tags`), so the
version shown in the app matches the release tag.

## Use

1. Open **Cutout Bar**.
2. Tap **Grant overlay permission** → allow "Display over other apps" → return.
3. Tap **Turn on bar**. Tap again (or the notification **Turn off** action) to turn it off.
4. Drag the **Bar height** slider or type an exact dp value to change the thickness live.

## Project layout

```text
AndroidManifest.xml   manifest, version 1.0, package cl.jplassnibatt.cutoutbar
build.sh              aapt2/javac/d8/apksigner build (no Gradle)
src/cl/jplassnibatt/cutoutbar/
    MainActivity.java   UI: status, bar-height slider + dp field, toggle
    CutoutBarService.java overlay service; barRect(WindowMetrics, heightDp, density)
    BootReceiver.java   restores bar after reboot
res/
    mipmap-*/           adaptive + legacy launcher icons (white background)
    drawable/ic_stat_bar.xml   notification icon (white silhouette)
    values/strings.xml, colors.xml, dimens.xml, themes.xml
```

## Icon

The launcher icon is an adaptive icon (`res/mipmap-anydpi-v26/ic_launcher.xml`) with a white
background and your logo as the foreground layer, centered inside the safe zone so OEM launcher
masks (circle/squircle/teardrop) don't clip it.

## Known limits

- Apps that hide overlays (banking, DRM video, some fullscreen games) will hide the bar.
- Touches inside the bar area are swallowed when the status bar is hidden (fullscreen/immersive
  apps); the status bar handles its own touches normally.
- Not shown on the lock screen; purely visual — app layout is unchanged.
- Auto bar thickness follows the device's cutout safe inset, clamped to 1/3 of screen height;
  manual values clamp to 16–160 dp and 1/3 axis.
