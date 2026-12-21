## PowerLauncher 0.9.4 Beta — Video wallpaper recovery

- Lightweight playback-position watchdog for locally cached PowerBackdrop video wallpapers; checks approximately every five seconds while Home is visible.
- After three unchanged samples, or a decoder error/preparation timeout, release the old player and restart the identical cached URI. Normal looping backward jumps count as progress; staggered samples reduce short-loop alignment.
- At most two consecutive automatic recovery attempts before static poster fallback. Stable playback, a new source or a fresh Home session renews the retry budget. No frame capture, network request, re-encoding or continuous background monitoring.
- Existing PowerBackdrop 0.5.0 Beta integration/plugin, quality profiles, package ID and release signing remain unchanged.
- Reported responsive playback at 1080p/60fps on Fire TV Stick 4K Plus and 720p/24fps on two Fire TV Stick Lites with 0.9.3. Watchdog policy is unit-tested; actual recovery on Fire OS remains to be verified. A decoder/compositor freeze with an advancing playback clock may not be detectable by this low-cost check.

Architecture-independent APKs retain the existing universal, ARMv7 and ARM64 release filenames. Upgrade in place.
