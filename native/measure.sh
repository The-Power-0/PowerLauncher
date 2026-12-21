#!/usr/bin/env bash
# Run on a workstation with ADB against one connected test TV.
# Starts Home and moves focus. Supply a serial as the first argument.
set -euo pipefail
serial=${1:?Supply the ADB serial}
pkg=com.power.powerlauncher
device=(adb -s "$serial" shell)
out="powerlauncher-$(date -u +%Y%m%dT%H%M%SZ)"
mkdir "$out"
"${device[@]}" dumpsys package "$pkg" | grep -E 'versionCode=|versionName=' > "$out/version.txt"
for i in {1..5}; do
    "${device[@]}" am start -S -W -n "$pkg/com.omeda.arc.MainActivity" >> "$out/cold.txt"
    sleep 5
done
"${device[@]}" dumpsys gfxinfo "$pkg" reset >/dev/null
"${device[@]}" 'for n in 1 2 3 4 5; do for key in 22 22 22 20 21 21 21 19; do input keyevent "$key"; done; done'
"${device[@]}" dumpsys gfxinfo "$pkg" framestats > "$out/frames.txt"
"${device[@]}" dumpsys meminfo "$pkg" > "$out/memory.txt"
echo "Saved $out. Compare equivalent layouts and wallpapers. Flutter Surface frames may be absent in gfxinfo. Confirm visual smoothness separately."
