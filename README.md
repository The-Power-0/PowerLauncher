<p align="center"><img src="assets/PowerLauncher_Master.svg" alt="PowerLauncher" width="440"></p>
<p align="center"><strong>PowerLauncher</strong> · Your TV, your home screen.</p>

[![Build](https://github.com/The-Power-0/PowerLauncher/actions/workflows/build.yml/badge.svg)](https://github.com/The-Power-0/PowerLauncher/actions/workflows/build.yml)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

PowerLauncher is an independent Android TV and Fire TV launcher, part of the Power software family. It is based on [Arc Launcher 1.3.0](https://github.com/meddouribadis/arclauncher/releases/tag/1.3.0) and retains the upstream history, license, and performance-focused native Android architecture.

## Native Home beta

PowerLauncher 0.9.12 Beta builds on the standalone native Android release. The launcher, settings, Watch Next and PowerBackdrop integration no longer depend on Flutter; Classic mode, online wallpaper services and the in-app updater are retired. The native visual presets and functionality remain. PowerBackdrop videos now play locally using server-optimized files, paired posters and the native Android video pipeline.

Upgrade in place from 0.9.1 or earlier PowerLauncher releases. Native settings, the previous provider selection, and the legacy SQLite layout are retained. The database is read-only and native layout changes remain separate. Third-party Arc Launcher settings are not automatically imported. Use Menu or Settings to customize Home.

The signed release contains Android bytecode and resources with no native ABI libraries. It uses the same package, Home component and signing certificate as before. The ARM32, ARM64 and universal release filenames contain identical APK bytes for existing Home Assistant updater compatibility. Hardware validation is still required; test on a secondary TV first.

## Features

- Customizable D-pad-friendly app grid, categories, focus indicators, accent colors, and status bar.
- Dynamic App Artwork follows each app’s currently enabled launcher activity, including seasonal icons and banners, with custom-artwork overrides.
- Watch Next carousel; clock and network usage widgets; OLED-friendly screensaver.
- Wallpaper-only Home mode with manual Back activation and a configurable inactivity timeout (30 seconds by default).
- Static and video wallpapers, time-based backgrounds, local slideshows, and Projectivy-compatible wallpaper plugins.
- A separate package ID (`com.power.powerlauncher`) and GitHub update channel, so Arc Launcher can remain installed while you evaluate PowerLauncher.
- On-demand wallpaper refresh via an authorized ADB command, without opening PowerLauncher.
- Corrected wallpaper provider discovery by explicitly retrieving service metadata (including older Fire OS/Android versions).

## Installation — 0.9.12 Beta

Download the signed APK for your device from [GitHub Releases](https://github.com/The-Power-0/PowerLauncher/releases/tag/v0.9.12-beta). The universal, ARM32 and ARM64 files are identical architecture-independent APKs; your existing automatic updater can keep using the ARM32 filename. Install with `adb install -r powerlauncher-0.9.12-beta.apk`. This is a beta release, not a production-stable build. A separate package does not automatically import Arc Launcher settings. Test on a spare or secondary TV before switching your primary launcher. Fire OS can restrict setting third-party home activities; keep a working fallback launcher.

## Wallpaper-only Home mode

Press **Back** on Home or leave the remote idle for 30 seconds to enjoy your wallpaper. The app grid, favorites, Watch Next, launcher branding, Settings button and wallpaper dimming are hidden, while enabled clock, date and network indicators remain visible. The wallpaper is not reloaded: static images, slideshows and native PowerBackdrop video loops continue normally, including scheduled refreshes and the video watchdog.

Press a navigation button, Select, Back or Menu to restore the launcher at the previous focused item; the first press only wakes the interface. Home also restores the interface when delivered to PowerLauncher. Settings dialogs and other apps do not run the Home idle timer.

Under **Settings → Remote & screensaver**, use **Wallpaper-only idle timeout** to select Off (manual only), 10, 15, 30 or 45 seconds, or 1, 2 or 5 minutes. **Back button behavior** offers Wallpaper-only mode, Return to top, or Start system screensaver. The previous explicit screensaver choice is retained; the old default Return to top becomes Wallpaper-only mode. This does not change Android's separate screensaver or sleep settings.

## Dynamic App Artwork

PowerLauncher automatically follows the currently enabled TV launch activity (or regular launcher activity when no TV entry exists). Returning Home verifies the component, artwork resource IDs and APK update time for previously loaded artwork. Package-change broadcasts and the Android launcher callback also trigger a debounced refresh. Unchanged artwork stays cached; only changed or manually invalidated artwork is decoded, off the UI thread. There is no background polling, network access or new service.

Long-press an app to **Choose custom artwork**, **Use current app artwork** or **Refresh app artwork**. Custom images retain priority and are not overwritten when the application changes its icon. Existing custom banners migrate without changes. **Settings → App artwork → Refresh all app artwork** requests a manual refresh. On Fire OS versions that ignore activity-alias banners, a distinct icon from the active alias takes precedence over the app-wide default banner. Category membership, ordering and favorites stay package-based.

For PowerPlay, enable its experimental Christmas home-screen artwork on the device and return Home. PowerLauncher reflects whichever alias PowerPlay actually enables; it does not change the app's holiday setting, download newer icons from GitHub or synchronize icon preferences between TVs. Android/Fire OS can delay alias changes; use the refresh menu if needed. Actual seasonal-icon behavior on Fire TV hardware is still to be verified.

## PowerBackdrop and instant refresh

Select the PowerBackdrop wallpaper provider within the launcher settings. Use [PowerBackdrop Plugin 0.5.0 Beta](https://github.com/The-Power-0/PowerBackdrop-Plugin/releases/tag/v0.5.0-beta), which permits the new `com.power.powerlauncher` package. Older plugin APKs only permit Arc Launcher. [PowerBackdrop 0.5.0 Beta](https://github.com/The-Power-0/PowerBackdrop/releases/tag/v0.5.0b1) adds the Home Assistant action.

```sh
adb shell am broadcast -a com.power.powerlauncher.REFRESH_WALLPAPER \
  -n com.power.powerlauncher/com.omeda.arc.WallpaperRefreshReceiver
```

The manifest requires the Android `DUMP` permission on the sender (normally available to an authorized ADB shell). The command takes no external URI or file path. It fetches only the selected provider, queues one request when the launcher activity is absent, and never launches an activity. It is a no-op if no provider is selected. If Android has force-stopped the launcher, open it once before sending a request. The normal 30-minute refresh remains a fallback. Broadcast delivery is not confirmation that the final image rendered. Fire OS hardware testing is pending.

## Video wallpaper performance

With PowerBackdrop 0.6.3b1 and PowerBackdrop Plugin 0.6.1 Beta, a dedicated Android Media3 engine plays verified local PowerBackdrop files directly into a SurfaceView using hardware codecs only. HEVC is negotiated on capable devices; older servers and plugins retain AVC compatibility. The native launcher remains independent of Flutter and the APK remains architecture-independent (no software codec or native ABI libraries). Local videos and other providers retain the existing Android VideoView path.

The wallpaper surface is sized to the decoded resolution; the launcher does not request an HDMI refresh-rate change. Muted video has no audio or subtitle tracks, small local buffers, and repeat-one playback. Home releases the decoder when leaving, and Wallpaper-only mode retains the existing surface. A 20-second first-frame timeout and roughly two-second frame-counter watchdog detect decoder and surface stalls. Local recovery uses increasing delays capped at 60 seconds, with no permanent failed state. App installation receives a grace period before any quality reduction. Critical memory-pressure hints trim background work and artwork without interrupting a healthy foreground decoder; a genuinely stalled or failed decoder still receives watchdog recovery. Three meaningful failures can request a lower tier; three consecutive eligible poor 30-second throughput windows can prepare a lower tier while the current video continues playing. The original requested quality is retained. The recognized 4K Plus profile uses a 12 MiB compressed-buffer target and 3–8 second buffering window; Lite and generic profiles are unchanged. After five minutes of stable rendering the preferred quality is retried, with a 15-minute promotion cooldown. Manual refresh retries the saved quality immediately. Preparation polling slows to two minutes after the initial pending window; steady-state polling remains 30 minutes. Physical Fire TV validation is pending.

Select 1080p/60 on Fire TV Stick Lite or 4K/60 on Fire TV Stick 4K Plus as experimental targets. Use the reported decoder, format, FPS, drop count, startup, process memory/CPU and input dispatch latency in Home Assistant before judging success. Playback measurements are renderer counters and sampled diagnostics, not verified display output or a claim of sustained 60 FPS. No device-specific performance results are available until tested on hardware.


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



