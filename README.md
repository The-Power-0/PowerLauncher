<p align="center"><img src="assets/PowerLauncher_Master.svg" alt="PowerLauncher" width="440"></p>
<p align="center"><strong>PowerLauncher</strong> · Your TV, your home screen.</p>

[![Build](https://github.com/The-Power-0/PowerLauncher/actions/workflows/build.yml/badge.svg)](https://github.com/The-Power-0/PowerLauncher/actions/workflows/build.yml)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

PowerLauncher is an independent Android TV and Fire TV launcher, part of the Power software family. It is based on [Arc Launcher 1.3.0](https://github.com/meddouribadis/arclauncher/releases/tag/1.3.0) and retains the upstream history, license, and performance-focused Flutter/Android architecture.

## Native Home beta

PowerLauncher 0.9.0 Beta introduces an Android Views home screen with D-pad navigation, category and banner controls, Watch Next, a local slideshow and muted video backgrounds. PowerBackdrop keeps the same refresh command.

Upgrade in place from 0.8.0. Keep your existing data. The native screen reads the old SQLite layout without rewriting it. Native pins and ordering are stored separately. Long-press a tile for editing. Open Settings → Classic mode to return to the Flutter interface. Press Menu in Classic to switch back.

This is a staged migration. Advanced styling, online slideshows, network usage and the in-app updater remain in Classic. Existing online slideshows start in Classic by default. File selection depends on a system document picker. Video providers must supply a compatible URI. This release does not change the PowerBackdrop server or plugin. Fire TV hardware performance, migration and video stability still require device validation. Test on one secondary TV first.

## Features across both modes

- Customizable D-pad-friendly app grid, categories, focus indicators, accent colors, and status bar.
- Watch Next carousel; clock and network usage widgets; OLED-friendly screensaver.
- Static and video wallpapers, time-based backgrounds, slideshow services, and Projectivy-compatible wallpaper plugins.
- A separate package ID (`com.power.powerlauncher`) and GitHub update channel, so Arc Launcher can remain installed while you evaluate PowerLauncher.
- On-demand wallpaper refresh via an authorized ADB command, without opening PowerLauncher.
- Corrected wallpaper provider discovery by explicitly retrieving service metadata (including older Fire OS/Android versions).

## Installation — 0.9.0 Beta

Download the signed APK for your device from [GitHub Releases](https://github.com/The-Power-0/PowerLauncher/releases/tag/v0.9.0-beta). The universal APK works for both supported ARM architectures; use the smaller ARM32 or ARM64 APK only if you have confirmed your device ABI. Install with `adb install -r powerlauncher-0.9.0-beta.apk`. This is a beta release, not a production-stable build. A separate package does not automatically import Arc Launcher settings. Test on a spare or secondary TV before switching your primary launcher. Fire OS can restrict setting third-party home activities; keep a working fallback launcher.

## PowerBackdrop and instant refresh

Select the PowerBackdrop wallpaper provider within the launcher settings. Use [PowerBackdrop Plugin 0.1.1 Beta](https://github.com/The-Power-0/PowerBackdrop-Plugin/releases/tag/v0.1.1-beta), which permits the new `com.power.powerlauncher` package. Older plugin APKs only permit Arc Launcher. [PowerBackdrop 0.1.1 Beta](https://github.com/The-Power-0/PowerBackdrop/releases/tag/v0.1.1b1) adds the Home Assistant action.

```sh
adb shell am broadcast -a com.power.powerlauncher.REFRESH_WALLPAPER \
  -n com.power.powerlauncher/com.omeda.arc.WallpaperRefreshReceiver
```

The manifest requires the Android `DUMP` permission on the sender (normally available to an authorized ADB shell). The command takes no external URI or file path. It fetches only the selected provider, queues one request when the launcher activity is absent, and never launches an activity. It is a no-op if no provider is selected. If Android has force-stopped the launcher, open it once before sending a request. The normal 30-minute refresh remains a fallback. Broadcast delivery is not confirmation that the final image rendered. Fire OS hardware testing is pending.

## Build from source

Use Flutter 3.41.9 and JDK 17 with the Android SDK. The `github` flavor is the sideload build.

```sh
flutter pub get
flutter test
flutter build apk --debug --flavor github --dart-define=ENABLE_SELF_UPDATER=true
```

The GitHub workflow validates the code and uploads a debug build artifact. A separate GitHub Actions release workflow tests, signs, verifies and publishes versioned beta APKs and SHA256 checksums. The in-app updater tracks stable releases; download beta updates from GitHub Releases. The upstream Play Store publishing automation is not used for this fork.

## Power ecosystem

- [PowerBackdrop](https://github.com/The-Power-0/PowerBackdrop) — Home Assistant wallpaper orchestration.
- [PowerBackdrop Plugin](https://github.com/The-Power-0/PowerBackdrop-Plugin) — compatible Android wallpaper provider (PowerLauncher support requires 0.1.1 beta).
- [PowerPlay](https://github.com/The-Power-0) and [PowerLink](https://github.com/The-Power-0/PowerLink).

## License and attribution

PowerLauncher is distributed under [GPL-3.0](LICENSE). It is a modified version of [Arc Launcher](https://github.com/meddouribadis/arclauncher) by Badis Meddouri, based on [LTvLauncher](https://github.com/LeanBitLab/LtvLauncher) and [FLauncher](https://gitlab.com/flauncher/flauncher) by Étienne Fesser. All upstream notices and source history are retained. The original authors and contributors are credited; this independent fork is not affiliated with or endorsed by the upstream projects, Google, or Amazon.

Please consider supporting [Arc Launcher development](https://github.com/sponsors/meddouribadis).
