# Native launcher 0.9.6 beta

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

## Dynamic artwork device regression
- Start with PowerPlay’s default launcher artwork. Switch to Christmas, return Home and wait for the active alias change; confirm the matching banner (or distinct icon on older Fire OS).
- Switch back to default, then repeat a rapid switch and verify that only the final artwork remains.
- Put PowerPlay in two categories and the favorites dock; all copies should update without changing positions or focus.
- Select custom artwork, toggle the PowerPlay alias, return Home and manually refresh; the custom image must remain. Select Use current app artwork to restore the active app image.
- Repeat after an APK update, after a cold launcher start, and on each Fire Stick. Compare navigation performance and PowerBackdrop video playback against 0.9.4.
- If an alias is not enabled on the device, a launcher refresh cannot switch it. Verify the app’s own setting first.

## Wallpaper-only device regression
- On Home with a static wallpaper and then a PowerBackdrop video, press Back and verify that only enabled status indicators remain; wallpaper dimming is removed and the video keeps looping.
- Idle for 30 seconds; verify automatic entry. Change the timeout to 10 seconds and Off and check that manual Back still works.
- Wake with D-pad, Select, Back and Menu. The initial press and any hold repeats must not activate an app; the previous item should regain focus.
- Open Settings or another app and wait longer than the timeout. The mode must not activate while Home is unfocused; returning Home starts a fresh timer.
- Trigger a PowerBackdrop update while wallpaper-only is active; verify the updated wallpaper and existing recovery watchdog. Repeat on each Fire Stick and verify the independent system screensaver settings.
