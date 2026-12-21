## PowerLauncher 0.9.6 Beta — Wallpaper-only mode

Enjoy your PowerBackdrop wallpaper without the app grid or other launcher chrome.

- Press **Back** on Home, or leave Home idle for **30 seconds** by default.
- The app grid, favorites, Watch Next, branding, settings button and wallpaper dimming disappear. Enabled clock, date and network indicators stay visible.
- Press a navigation key, Select, Back or Menu to wake the interface and return to its previous focused item. The wake gesture is consumed to avoid accidental launches. Home also restores the interface when delivered by the OS.
- **Settings → Remote & screensaver → Wallpaper-only idle timeout:** Off (manual only), 10s, 15s, 30s, 45s, 1m, 2m or 5m.
- **Back button behavior:** Wallpaper-only, Return to top, or Start system screensaver. The old default Return to top becomes Wallpaper-only; an explicit screensaver preference is retained.
- Static wallpapers, slideshows and native video loops continue in place, including PowerBackdrop updates and the video watchdog. A one-shot Home timer is paused for settings dialogs and other apps; there is no new service or polling.
- Dynamic App Artwork, custom artwork, launcher layout, package ID and release signing are retained.

### Installation

Upgrade in place with the signed universal, ARMv7 or ARM64 APK. All three filenames contain the same ABI-independent native Android app for compatibility with existing Home Assistant updaters. No PowerBackdrop or Home Assistant update is needed.

### Validation

The native idle-policy, focus/wake handling and existing regression suite are checked by CI, which also verifies APK structure, signing identity, version metadata and checksums. Physical Fire TV testing of wallpaper-only mode remains pending; test on a secondary TV first. This feature does not replace Android's system screensaver or sleep behavior.
