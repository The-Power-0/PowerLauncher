# PowerLauncher 0.9.10 Beta

Rendering and wallpaper-only efficiency, building on 0.9.9.
- Suspend artwork workers, package metadata checks, Watch Next polling and pending hero updates when the grid is hidden. Defer section rendering and resume on wake; wallpaper updates and recovery continue.
- Stop drawing the decorative root gradient after video renders; restore it whenever the poster/fallback is needed.
- Avoid repeated identical bitmap and status text assignments. Preserve visible artwork across temporary suspension.
- Preserve existing focus, theme, hardware decoding and resource profiles. About now reports the installed package version.

Physical GPU composition and Fire TV stability benchmarking remain pending.
