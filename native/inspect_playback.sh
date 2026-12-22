#!/usr/bin/env bash
# Non-disruptive snapshot. Run while wallpaper is already playing, with the
# same resolution and launcher mode for each A/B test. No root required.
set -euo pipefail
serial=${1:?Supply the ADB serial}
out="wallpaper-$(date -u +%Y%m%dT%H%M%SZ)"
mkdir "$out"
device=(adb -s "$serial" shell)
pkg=com.power.powerlauncher
capture() { local name=$1; shift; "${device[@]}" "$@" >"$out/$name.txt" 2>&1 || true; }
capture model getprop ro.product.model
capture version dumpsys package "$pkg"
capture memory dumpsys meminfo "$pkg"
capture cpu dumpsys cpuinfo
capture graphics dumpsys gfxinfo "$pkg" framestats
capture compositor dumpsys SurfaceFlinger
capture codecs dumpsys media.codec
capture thermal dumpsys thermalservice
adb -s "$serial" logcat -d -s PowerLauncher PowerBackdrop >"$out/playback.txt" 2>&1 || true
echo "Saved $out. Some Fire OS diagnostic services may deny access. Compare equivalent conditions; decoder counters do not guarantee physical display cadence."
