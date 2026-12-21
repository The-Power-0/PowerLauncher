## PowerLauncher 0.9.5 Beta — Dynamic App Artwork

- Automatically follows currently enabled Android/Fire TV launcher activities, including PowerPlay’s Christmas icon and other dynamic icons.
- Refreshes on package/component changes and verifies loaded artwork metadata when returning Home; recognizes component switches, APK updates and icon/banner resource changes.
- On devices that ignore an activity alias’s banner, a distinct alias icon is preferred to an inherited application-wide default banner.
- Existing custom banners/images always take priority. Long-press an app to choose custom artwork, restore its current app artwork or request a refresh. Settings → App artwork offers a global refresh.
- Keeps favorites, categories, app ordering and the current focus intact for artwork-only changes. Updates all copies of the same app tile without discarding the previous image before the new one is ready.
- Reuses the native visible-first decoder and 12 MiB cache; no polling service, extra network traffic or full-grid bitmap decoding on every Home press.
- Retains the 0.9.4 video wallpaper watchdog and all existing PowerBackdrop integration, package ID and signing. No changes to PowerPlay or Home Assistant are required.

The release includes automated artwork-selection and invalidation policy checks. Actual Fire OS alias switching, performance and display behavior on the three target devices still require hardware verification. PowerLauncher follows the alias enabled by the installed app, rather than forcing a holiday preference on other devices.

Upgrade in place with the architecture-independent universal, ARMv7 or ARM64 APK.
