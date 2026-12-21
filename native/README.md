# Native Home migration

## Feature parity in 0.9.1 beta

| Area | Native Home | Remaining work / qualification |
| --- | --- | --- |
| App grid, rows | Android Views, labels, density, focus, custom banners | Hardware visual/focus validation; remaining exact Classic layout options |
| Categories | Membership, sort, order, rename, native pins, dock, spacers, hidden apps | Read-only Classic migration and separate overlays; bidirectional sync not implemented |
| Watch Next | Poster carousel, preview, metadata, playback progress if supplied, filters, deep links | Verify old Fire OS providers, deep links and item refresh |
| Wallpaper | PowerBackdrop/provider discovery, explicit refresh, still, video, local slideshow, scheduled day/night | Online sources and exact Classic gradient catalog not yet ported |
| System chrome | Date/time, connection, usage, key sounds, screensaver clock style | OS permission and screensaver availability vary |
| Updater | Existing external ADB/GitHub update path | In-app updater still uses Classic |
| Native-only package | Native home needs no Flutter rendering | Flutter remains bundled for fallback; remove only after parity and physical regression testing |

## Performance budget

No animated blur, always-running home animations, or UI-thread artwork reads. Focus uses at most a 105 ms transform. Wallpaper, installed banners and Watch Next queries/posters have independent workers, with bounded artwork concurrency and a 12 MiB bitmap cache. Video is muted, optional and stops on pause. Layout reads capture the legacy schema without changing it. This is a design budget, not a measured FPS or RAM claim.

## Testing native Home

Run `bash native/measure.sh SERIAL` on a test TV before and after installing the signed update. This restarts Home five times and moves focus. Run only while the TV is free. Repeat with the same static wallpaper and a muted 720p video. Compare median startup, total PSS, time to first usable focus and any visible stalls. Android gfxinfo alone may omit Flutter frames.

Before updating, record grid, hidden apps, banner overrides, wallpaper source and favorites. Install with `adb install -r`. Compare cold start on Android 9 Stick Lite and Android 11 4K Plus. Test D-pad focus at row edges, long-press options, dock order, category restore, Watch Next media launch, offline fallback, PowerBackdrop refresh while another app is active, and switching back from Classic with Menu. Test clock and usage permissions, local picker cancellation, time-based wallpaper and video disabled. Confirm video stops on pause and audio playback is unaffected. Keep Arc available during testing.

`python3 native/test_home.py` verifies the SQL reader against a schema fixture and static component/performance contracts. It is not a substitute for real-device instrumentation.

## Next milestones

1. Finish native online source handling, updater and remaining customization/settings.
2. Run Android 9 and 11 physical regression tests, compare cold/warm start, PSS and DPAD jank with the previous version.
3. Publish a separate native-only experimental build, keeping package/upgrade compatibility and a documented rollback path.
4. Retire Flutter/Classic only after feature and migration validation.
