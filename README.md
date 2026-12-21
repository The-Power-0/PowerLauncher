<p align="center"><img src="assets/PowerLauncher_Master.svg" alt="PowerLauncher" width="440"></p>
<p align="center"><strong>PowerLauncher</strong> · Your TV, your home screen.</p>

[![Build](https://github.com/The-Power-0/PowerLauncher/actions/workflows/build.yml/badge.svg)](https://github.com/The-Power-0/PowerLauncher/actions/workflows/build.yml)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

PowerLauncher is an independent Android TV and Fire TV launcher, part of the Power software family. It is based on [Arc Launcher 1.3.0](https://github.com/meddouribadis/arclauncher/releases/tag/1.3.0) and retains the upstream history, license, and performance-focused native Android architecture.

## Native Home beta

PowerLauncher 0.9.4 Beta builds on the standalone native Android release. The launcher, settings, Watch Next and PowerBackdrop integration no longer depend on Flutter; Classic mode, online wallpaper services and the in-app updater are retired. The native visual presets and functionality remain. PowerBackdrop videos now play locally using server-optimized files, paired posters and the native Android video pipeline.

Upgrade in place from 0.9.1 or earlier PowerLauncher releases. Native settings, the previous provider selection, and the legacy SQLite layout are retained. The database is read-only and native layout changes remain separate. Third-party Arc Launcher settings are not automatically imported. Use Menu or Settings to customize Home.

The signed release contains Android bytecode and resources with no native ABI libraries. It uses the same package, Home component and signing certificate as before. The ARM32, ARM64 and universal release filenames contain identical APK bytes for existing Home Assistant updater compatibility. Hardware validation is still required; test on a secondary TV first.

## Features

- Customizable D-pad-friendly app grid, categories, focus indicators, accent colors, and status bar.
- Watch Next carousel; clock and network usage widgets; OLED-friendly screensaver.
- Static and video wallpapers, time-based backgrounds, local slideshows, and Projectivy-compatible wallpaper plugins.
- A separate package ID (`com.power.powerlauncher`) and GitHub update channel, so Arc Launcher can remain installed while you evaluate PowerLauncher.
- On-demand wallpaper refresh via an authorized ADB command, without opening PowerLauncher.
- Corrected wallpaper provider discovery by explicitly retrieving service metadata (including older Fire OS/Android versions).

## Installation — 0.9.4 Beta

Download the signed APK for your device from [GitHub Releases](https://github.com/The-Power-0/PowerLauncher/releases/tag/v0.9.4-beta). The universal, ARM32 and ARM64 files are identical architecture-independent APKs; your existing automatic updater can keep using the ARM32 filename. Install with `adb install -r powerlauncher-0.9.4-beta.apk`. This is a beta release, not a production-stable build. A separate package does not automatically import Arc Launcher settings. Test on a spare or secondary TV before switching your primary launcher. Fire OS can restrict setting third-party home activities; keep a working fallback launcher.

## PowerBackdrop and instant refresh

Select the PowerBackdrop wallpaper provider within the launcher settings. Use [PowerBackdrop Plugin 0.5.0 Beta](https://github.com/The-Power-0/PowerBackdrop-Plugin/releases/tag/v0.5.0-beta), which permits the new `com.power.powerlauncher` package. Older plugin APKs only permit Arc Launcher. [PowerBackdrop 0.5.0 Beta](https://github.com/The-Power-0/PowerBackdrop/releases/tag/v0.5.0b1) adds the Home Assistant action.

```sh
adb shell am broadcast -a com.power.powerlauncher.REFRESH_WALLPAPER \
  -n com.power.powerlauncher/com.omeda.arc.WallpaperRefreshReceiver
```

The manifest requires the Android `DUMP` permission on the sender (normally available to an authorized ADB shell). The command takes no external URI or file path. It fetches only the selected provider, queues one request when the launcher activity is absent, and never launches an activity. It is a no-op if no provider is selected. If Android has force-stopped the launcher, open it once before sending a request. The normal 30-minute refresh remains a fallback. Broadcast delivery is not confirmation that the final image rendered. Fire OS hardware testing is pending.

## Video wallpaper performance

With PowerBackdrop 0.5.0 Beta, select an image, video or GIF in your Home Assistant library. The server produces an optimized muted H.264 MP4 per quality profile and the plugin caches it locally. Home uses the Android native video surface, loops only while visible, releases playback when leaving Home, and falls back to the paired JPEG poster on errors or slow preparation. Downloads and provider requests run outside the UI thread; bounded retries cover server processing. A lightweight watchdog checks the cached PowerBackdrop video's playback position roughly every five seconds. After three consecutive unchanged samples, it releases and recreates the video surface from the same local file, with at most two automatic recoveries before falling back to the poster. A stable minute of observed progression or a new source resets the budget. It also covers decoder errors and preparation timeouts, and runs only while Home is visible; it cannot detect a frozen rendered frame if the playback clock continues advancing. No new Flutter, player SDK, streaming service or transcoder is bundled. For older Fire TV Sticks, start at 720p/15fps or 480p/15fps; choose 1080p/30fps on the 4K device after testing. Hardware decoding and responsiveness depend on each TV's codec implementation. Compare navigation, dropped frames, memory and CPU with still wallpapers before enabling higher quality. Existing local video and other providers are retained.

## Build from source

Use JDK 17, Gradle 8.13 and the Android SDK (platform 36). The build is independent of Flutter.

```sh
python3 native/test_home.py
gradle -p android :app:assembleDebug
python3 native/verify_apk.py build/app/outputs/apk/debug/app-debug.apk
```

CI compiles the native app, verifies that its APK has no Flutter classes, assets or native ABI libraries, and publishes signed beta packages with checksums. Update through Home Assistant or GitHub Releases. Legacy Flutter source is retained for reference and attribution, but is not part of the native build.

## Power ecosystem

- [PowerBackdrop](https://github.com/The-Power-0/PowerBackdrop) — Home Assistant wallpaper orchestration.
- [PowerBackdrop Plugin](https://github.com/The-Power-0/PowerBackdrop-Plugin) — compatible Android wallpaper provider (PowerLauncher support requires 0.1.1 beta).
- [PowerPlay](https://github.com/The-Power-0) and [PowerLink](https://github.com/The-Power-0/PowerLink).

## License and attribution

PowerLauncher is distributed under [GPL-3.0](LICENSE). It is a modified version of [Arc Launcher](https://github.com/meddouribadis/arclauncher) by Badis Meddouri, based on [LTvLauncher](https://github.com/LeanBitLab/LtvLauncher) and [FLauncher](https://gitlab.com/flauncher/flauncher) by Étienne Fesser. All upstream notices and source history are retained. The original authors and contributors are credited; this independent fork is not affiliated with or endorsed by the upstream projects, Google, or Amazon.

Please consider supporting [Arc Launcher development](https://github.com/sponsors/meddouribadis).



