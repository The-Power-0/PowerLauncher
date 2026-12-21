"""Release guard: one ABI-independent Android APK, no Flutter classes or assets."""
import pathlib, sys, zipfile
apk = pathlib.Path(sys.argv[1])
with zipfile.ZipFile(apk) as z:
    names = z.namelist()
    forbidden = [n for n in names if n.startswith("lib/") or "flutter_assets" in n or "libflutter" in n or "libapp.so" in n]
    assert not forbidden, f"Unexpected architecture-specific code or Flutter assets: {forbidden}"
    dex = [n for n in names if n.startswith("classes") and n.endswith(".dex")]
    assert dex, "No Android bytecode"
    contents = b"".join(z.read(n) for n in dex)
    for marker in (b"Lio/flutter/", b"Lcom/omeda/arc/ClassicActivity;"):
        assert marker not in contents, f"Unexpected class: {marker}"
    for marker in (b"Lcom/omeda/arc/MainActivity;", b"Lcom/omeda/arc/WallpaperRefreshReceiver;", b"Ltv/projectivy/plugin/wallpaperprovider/api/IWallpaperProviderService;"):
        assert marker in contents, f"Missing launcher or provider component: {marker}"
print(f"Verified {apk.name}: {apk.stat().st_size:,} bytes; no Flutter runtime, assets or native ABI libraries")
