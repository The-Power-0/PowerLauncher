## PowerLauncher 0.9.1 Beta — Native Home refinement

- New cinematic, minimal and compact appearance presets: rounded artwork, subtle static wallpaper dimming, branded status header, customizable accent/focus, and optional favorites dock.
- Expanded D-pad settings for category creation, renaming, membership, sorting, row/grid layout, spacers and hidden apps.
- Watch Next preview, episode information, progress when supplied by the provider, app filters and configurable item limit.
- Native PowerBackdrop provider selection/configuration/refresh, local image and video selection, configurable slideshow interval, day/night options and optional video playback.
- Native clock/date settings, connection status, optional usage statistics and system screensaver settings.
- Visible-first image loading, sampled images, a 12 MiB artwork cache and isolated app and Watch Next image workers. Wall playback pauses when Home is not foreground.

Upgrade-compatible package and signing key; no PowerBackdrop update required. Classic remains available for online wallpapers and the updater. Native layout overlays do not write to the Classic database.

**Beta limitations:** no hardware measurements or visual validation on Fire TV have been performed for this build. Document picker, Watch Next access, usage stats and screen saver launch depend on the OS. Provider video compatibility depends on the media URI/codec. This is a staged migration, not a Flutter-free APK or full parity. Test on a secondary Stick Lite first.

Use the universal APK unless the device ABI is known. All APKs are signed; SHA256SUMS is provided.
