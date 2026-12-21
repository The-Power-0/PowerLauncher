# Testing native Home

Run `bash native/measure.sh SERIAL` on a test TV before and after installing the signed update. This restarts Home five times and moves focus. Run only while the TV is free. Repeat with the same static wallpaper and a muted 720p video. Compare median startup, total PSS, time to first usable focus and any visible stalls. Android gfxinfo alone may omit Flutter frames.

Before updating, record the existing grid, hidden apps, banner overrides, wallpaper source and favorites. Install with adb install -r. Check the same entries after cold start. Test Home from PowerPlay, app install/uninstall, offline wallpaper fallback, a PowerBackdrop refresh while another app is active, and return from Classic with Menu. Confirm video stops on pause and audio playback is unaffected. Keep Arc available during testing.

The migration reader opens db.sqlite read-only and stores native edits separately. The native layout does not reproduce Classic spacers, all row heights, hero layout or every visual preference. Classic mode retains those features.