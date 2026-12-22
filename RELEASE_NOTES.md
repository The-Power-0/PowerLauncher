# PowerLauncher 0.9.8 Beta

Playback reliability update for PowerBackdrop, particularly 4K60/1080p60 HEVC wallpapers.

- Fix critical memory pressure permanently stopping video playback. Release the decoder and automatically retry the verified local file without needing a refresh.
- Monitor rendered frames, surface validity, buffering and playback state rather than trusting the advancing media clock. Recover first-frame timeouts and actual stalls with bounded retry delays (up to 60 seconds), without a terminal static state.
- Resume cached playback immediately when returning to Home. Cancel recovery and release decoder resources when leaving Home. Ignore stale callbacks from previous decoder instances.
- Protect preferred quality during app installation and temporary resource pressure. Only repeated non-transient failures request lower tiers. Retry preferred quality after sustained stability, with a promotion cooldown.
- Keep provider preparation polling alive with bounded backoff, and isolate playback diagnostics from the wallpaper-fetch worker.
- Preserve hardware-only Media3/SurfaceView playback, mute/no audio track, no display mode changes, native launcher functionality, package and signing identity.

Compatible with existing PowerBackdrop 0.6.3b1 and PowerBackdrop Plugin 0.6.1-beta. No new transcode is required for unchanged prepared files. Install the signed APK over the previous beta. Physical Fire TV stress testing remains pending; this update does not guarantee that every source can play at the selected quality under all resource conditions.
