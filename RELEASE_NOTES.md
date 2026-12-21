## PowerLauncher 0.9.2 Beta — Native-only milestone

- Standalone Android Gradle build with no Flutter SDK, engine, Dart assets or Classic activity.
- Keeps 0.9.1 native visuals, categories, app customization, Watch Next, clock and existing PowerBackdrop compatibility.
- Existing native preferences and read-only legacy layout preserved; retired Classic selection is ignored.
- Same application ID, home activity, signing key and ADB wallpaper refresh command.
- Online wallpaper services and in-app updater intentionally removed. Use Home Assistant or GitHub.
- No new video functionality in this release; the existing experimental playback is unchanged. Coordinated video delivery is planned for 0.9.3 and PowerBackdrop/PowerBackdrop Plugin 0.5.0 beta.

The APK contains no architecture-specific libraries, so universal, ARMv7 and ARM64 downloads are byte-identical; filenames are retained for automatic update scripts.

**Experimental beta:** signed APK validation does not replace real Fire OS testing. Test on one secondary Fire Stick first. Keep Arc Launcher or the system launcher available. No hardware memory/startup benchmark has been measured for this release.
