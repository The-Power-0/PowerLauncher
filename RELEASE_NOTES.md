# PowerLauncher 0.9.13 Beta — Foreground Resource Isolation

- Require a resumed, focused, top-resumed (where supported) and interactive Home before starting or recovering video wallpaper. Immediately release the wallpaper player on focus loss, pause, top-resumed loss or screen-off.
- Cancel wallpaper polling, watchdog/retry callbacks, status polling and artwork scheduling when covered. Keep Home Assistant refresh commands pending until Home is foreground again.
- Invalidate stale wallpaper, layout, Watch Next, usage and artwork jobs; skip queued/outdated work and discard results from a previous foreground session. An already executing Binder call or blocking I/O may still finish; it cannot restart the player.
- Trim app artwork buffers when Home stops, retaining the cached wallpaper poster and selected video URI for quick return. A foreground dialog also suspends wallpaper playback until the Home window regains focus.
- Add foreground transition and decoder-release logs plus lifecycle regression tests.
- Preserve existing 4K60 hardware decoding, wallpaper-only mode while Home has focus, signing identity and HA-compatible APK names.

No PowerBackdrop plugin or integration update required. Actual Fire TV resource usage and transition latency still require device validation; this release does not claim zero process CPU or instantaneous interruption of external I/O.
