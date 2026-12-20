## PowerLauncher 0.8.0 Beta

The first public beta of PowerLauncher, based on Arc Launcher 1.3.0.

- New Power Home branding, independent package `com.power.powerlauncher` and GitHub release channel.
- Corrected wallpaper-provider service metadata discovery and binding, addressing missing PowerBackdrop entries on older Fire OS devices (physical-device verification pending).
- Authorized, explicit ADB wallpaper refresh with request coalescing, deferred refresh when the activity is absent, and no foreground activity launch.
- Preserves the last working wallpaper on provider failures; normal polling remains as fallback.

### Installation

Install the universal APK if you are unsure which ABI your device supports. The smaller ARM32 (`armeabi-v7a`) and ARM64 (`arm64-v8a`) builds are also provided. Check `adb shell getprop ro.product.cpu.abilist` if choosing a split. This package installs alongside Arc; settings are not automatically migrated. Keep a working fallback launcher.

For centralized wallpapers, upgrade to [PowerBackdrop Plugin 0.1.1 Beta](https://github.com/The-Power-0/PowerBackdrop-Plugin/releases/tag/v0.1.1-beta) and [PowerBackdrop integration 0.1.1 Beta](https://github.com/The-Power-0/PowerBackdrop/releases/tag/v0.1.1b1). Select PowerBackdrop in the new launcher. To request a refresh explicitly:

```sh
adb shell am broadcast -a com.power.powerlauncher.REFRESH_WALLPAPER -n com.power.powerlauncher/com.omeda.arc.WallpaperRefreshReceiver
```

ADB shell must hold Android's DUMP permission. A delivered broadcast does not prove the image was rendered. If force-stopped, open PowerLauncher once. In-app update checks follow the stable release channel; use GitHub Releases for betas.

**Beta:** automated tests, APK construction and signature verification are release gates. Fire TV Stick Lite (Fire OS/Android API 28) and Stick 4K Plus (API 30) still need real-device testing. GPL-3.0; upstream authors and license retained.
