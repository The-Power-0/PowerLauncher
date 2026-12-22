# Native launcher 0.9.12 beta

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

## Hardware wallpaper verification
- Install all three beta builds. Compare 720p24/1080p60 on Lite and 1080p60/4K60 on 4K Plus. Select a real 60 FPS source, allow processing, wait 60s on Home and inspect device metrics in HA.
- Test 30 minutes looping, while navigating and in wallpaper-only mode, then launch PowerPlay and return. Check no HDMI mode change and no decoder when Home is paused.
- Verify an older HA/plugin delivers AVC, no network retains the cached video, unsupported HEVC falls back, a changed assignment resets downgrades, and other providers/local videos still play.
- Target under 1% dropped frames and responsive D-pad. Renderer counts are not physical display verification. Logcat: `adb logcat -d -s PowerLauncher PowerBackdrop`.

## Recovery device regression (0.9.9)
- Set Living Room to HEVC 4K60 and the Lite devices to HEVC 1080p60. Let each finish preparing; verify hardware decoder name and frame counts.
- While Home is visible, install/update PowerCast or another APK. Exercise memory pressure (where supported: `adb shell am send-trim-memory com.power.powerlauncher RUNNING_CRITICAL`). Verify video resumes automatically, including with the launcher chrome hidden. Temporary poster display is expected during decoder restart.
- Launch a full-screen video app, return to Home, then repeat after sleep/wake and a network interruption. Verify the locally cached loop starts without waiting for HA and no decoder stays allocated while Home is paused.
- Force repeated decoder interruptions; verify retry delay is bounded, lower tiers are only requested after repeated non-transient failures, the last tier keeps retrying, and stable playback eventually retries the preferred quality. Change the selected wallpaper during recovery and confirm no callbacks restore the old assignment.
- Keep HA unavailable during recovery and confirm diagnostics do not delay playback. Restore connectivity and check that pending provider work completes.

## Resource profiles (0.9.9)
- Lite / Android low-RAM: 4 MiB artwork cache, one local artwork worker, 4 MiB Media3 target buffer, smaller artwork. 4K Plus at 0.9.9: 8 MiB artwork cache, two workers, 8 MiB video target (increased to 12 MiB in 0.9.12). Unknown devices retain the standard budget.
- Install/update apps while playing video, verify the existing artwork stays visible, package events settle for seven seconds before metadata refresh, and fresh icons appear afterwards. Android may deliver package events only after installation; this is not an installer-wide lock.
- Signal memory pressure and verify artwork does not immediately refill; foreground recovery is automatic after the 15/30-second grace period. Keep the same wallpaper and compare PSS and frame counts against 0.9.8. These are starting budgets, not measured optimal values.

## Rendering and wallpaper-only mode (0.9.10)
- Compare `adb shell dumpsys SurfaceFlinger` and gfxinfo while Home shows its grid and while wallpaper-only mode is active. Verify the live surface stays attached and the configured gradient reappears on a failed/static wallpaper.
- While idle, install an app or let Watch Next refresh. On wake, check deferred app and Watch Next updates, focus restoration, navigation, and artwork. In-flight work may finish, but hidden sections do not rebuild until wake.
- Verify app icon transparency, static wallpaper, gradient and every appearance preset. This release avoids duplicate bitmap/status assignments without changing the existing theme.

## Native playback tuning (0.9.11)
- The hardware wallpaper engine uses Media3's content-only progressive data source with the existing read-only, revision-checked provider descriptor. The plugin already downloads and validates media before atomic activation; no new plugin is needed.
- Wallpaper & PowerBackdrop settings includes "Experimental asynchronous decoder (Android 7–11)". The experiment is off by default, and Android 12+ continues to use Media3 defaults. A decoder failure or watchdog recovery while forced asynchronous queueing is active disables the override for the remainder of the activity session; toggling the setting resets this guard. Critical memory pressure alone does not disable it.
- Compare cold start, rendered/dropped frames, input delays, memory and decoder restarts on each stick with the experiment off and on. Run `native/inspect_playback.sh SERIAL` at equivalent points in each run; some diagnostics may be unavailable on Fire OS.
- Verify unchanged video assignment does not reload the paired poster; a changed revision updates it. Test provider unavailability, video-to-static, source switching, display resizing and repeated loops. Compatible repeat-one loops retain the existing player; switching a different revision still releases the old decoder before preparing the next.

## Playback continuity (0.9.12)
- On recognized 4K Plus devices that are not flagged low-RAM, the 12 MiB compressed-buffer target and 3–8 second buffering window replace the earlier 8 MiB target and 1–5 second window; other profiles retain their previous limits. The new tuning still requires physical A/B validation.
- Keep 4K60 assigned and watch several loops while installing an app or exercising memory pressure. A memory notification now trims nonessential artwork and grants a recovery grace period without releasing the foreground decoder. Actual frame stalls and codec errors still recover.
- Verify that three consecutive eligible poor-throughput windows can request a temporary lower-quality rendition without stopping the current video while the new one is being prepared. One healthy window resets the streak. Verify actual stalled frames still trigger the independent watchdog.
- In `adb logcat -d -s PowerLauncher PowerBackdrop`, compare buffering start/end, loop transition, interval FPS/drops, memory hints, decoder errors and retry messages. Correlate with the event time and current device quality. The current backend accepts low-throughput status without schema changes.
