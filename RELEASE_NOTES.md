# PowerLauncher 0.9.11 Beta

Native playback tuning, building on 0.9.9 and 0.9.10.
- Explicit content-only progressive MP4 playback on the existing read-only PowerBackdrop provider descriptor, without adding a software codec or network path.
- Avoid rereading an already displayed immutable revision-specific video poster on provider refresh.
- Keep the video surface aspect ratio correct when the root layout changes, without repeatedly resizing the decoder buffer.
- Experimental asynchronous MediaCodec queueing on Android 7–11, off by default; automatically revert to Media3's default for the activity session if the experiment fails. Android 12+ retains the library default.
- Add a non-disruptive ADB snapshot script for frame, memory, CPU, compositor, codec and thermal diagnostics where available.
- Retain existing decoder watchdog, quality selection, resource profiles and wallpaper-only mode. Different media revisions still use one decoder at a time.

Existing PowerBackdrop and its plugin already support validated local descriptors and atomic cache replacement, so neither requires an update. No new transcode is required. Actual device A/B benchmarks and long-duration testing remain pending.
