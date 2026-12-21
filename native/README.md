# Native launcher 0.9.2 beta

The active Android build includes only the native launcher, screensaver, refresh receiver and vendored Projectivy provider API. Flutter-era files are retained as reference and legacy data remains readable. No Flutter SDK is needed to build. Online sources and in-app updates are deliberately out of scope.

## Upgrade checks
- Keep the same package and release signing identity. Use adb install -r.
- Keep Arc or the system home available while evaluating on a secondary TV.
- Verify the imported database, native customization, D-pad focus, Watch Next launches, hidden apps and favorites.
- Verify PowerBackdrop selection, manual refresh, cached wallpaper on network outage and queued refresh from another app.
- Confirm clock/screen saver settings, local picker and foreground-only experimental video.
- Compare cold/warm start, PSS and frame timing using native/measure.sh before and after. There is no measured performance claim yet.

## Build validation
Run python3 native/test_home.py for static and SQL schema checks; use native/verify_apk.py on the assembled debug or release APK to verify absence of Flutter and ABI-specific payloads.

## Next milestone
0.9.3 will focus on coordinated server-side video wallpaper support with PowerBackdrop and its plugin at 0.5.0 beta. No changes to those repositories are included in 0.9.2.
