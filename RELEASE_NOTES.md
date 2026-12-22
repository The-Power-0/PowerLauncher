# PowerLauncher 0.9.12 Beta

Playback continuity update targeting intermittent 4K60 wallpaper pauses on Fire TV Stick 4K Plus.

- Preserve healthy foreground hardware playback when Android reports critical memory pressure; trim artwork and background resources instead. Invisible players are still released, and real decoder errors or stalled frames still trigger watchdog recovery.
- Increase the recognized Fire TV Stick 4K Plus profile's compressed-buffer target from 8 to 12 MiB and its buffering window from 1–5 to 3–8 seconds. Lite, low-RAM and generic device profiles retain their existing budgets.
- Require three consecutive eligible poor 30-second throughput samples before automatically requesting a lower-quality rendition. Continue playing the current video during preparation rather than restarting the decoder solely because rendered FPS dropped. Healthy samples clear the streak; the saved preferred quality and automatic restoration policy remain intact.
- Log buffering transitions, buffered duration, interval FPS and dropped frames, and throttled repeat transitions to make intermittent pauses easier to diagnose.
- Retain previously released native UI, hardware decoding, local content-only playback, preferred quality selection and optional asynchronous decoder settings.

No PowerBackdrop integration or plugin update is required, and no new transcode is required. This beta targets plausible sources of reported freezes; actual Living Room logs and physical 4K60 endurance testing are still needed to verify the cause and improvement. The revised 4K Plus buffering targets are engineering tuning choices, not measured device benchmarks.
