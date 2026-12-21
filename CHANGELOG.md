# PowerLauncher 0.9.7 Beta

- Dedicated hardware-only local PowerBackdrop player with direct video surface, HEVC support, bounded buffers, muted looping and no HDMI mode switching.
- Observe rendered output, decoder errors, startup, two bounded throughput samples and fallback to lower video renditions before still art.
- Longer processing retry window and sampled performance reporting in HA.
- Retain wallpaper-only mode, existing provider compatibility, signing identity and updater filenames.

# PowerLauncher 0.9.6 Beta

- Add Wallpaper-only Home mode: press Back or leave Home idle for 30 seconds to hide launcher chrome and dimming while keeping configured status indicators.
- Configurable inactivity timeout: Off, 10, 15, 30, 45, 60, 120 or 300 seconds; selectable Back button action.
- Restore the previous selection on navigation, consuming the wake press, its repeats and release so it cannot launch an app unintentionally.
- Keep static and video wallpaper surfaces, PowerBackdrop refreshes and video recovery intact. Cancel the idle timer when Home loses window focus or pauses.
- Retain Dynamic App Artwork and the existing package, release signing and architecture-compatible updater filenames.

# PowerLauncher 0.9.5 Beta

- Dynamic App Artwork: follow the current enabled launcher component and detect alias, artwork-resource and APK-version changes when returning Home or receiving package events.
- Prefer an active alias’s distinct icon over an inherited/default banner when the OS does not expose its distinct banner.
- Preserve custom artwork, category order, favorites, hidden apps and focus. Refresh an individual app or all app artwork on demand.
- Keep the existing bounded async artwork loader; no polling service or additional network access.
- Retain 0.9.4 video wallpaper recovery, package ID and signing.

# Changes from the original

### Features
* Allow users to customize the date widget format, making it possible to display the [date, time](https://pub.dev/documentation/intl/latest/intl/DateFormat-class.html), and any arbitrary text, or to hide it completely.
* Choose what the back button does while being in the launcher: Nothing, Show a fullscreen clock, Show screensaver (a.k.a Ambient Mode).
* Show the active network status next to the date widget.
* Allow users to hide the application category titles.
* Clicking or tapping on an application card now opens it.
* Ability to disable the navigation keys sound.
* The app bar can now hide automatically while not focused.
* Map "Escape" key to the "Back" action.
* Translate to Spanish.

### Removals
* Firebase analytics and crashlytics services.
* Unsplash integration.

### Misc
* Upgrade Flutter version from 3.7.5 to 3.24.5.
* Replace Kotlin code with Java.
* Set new language versions: Java (17), Dart (greater than or equal to 3.4.3).
* Change versioning scheme to \<year>.\<month>.\<monthly release number>
