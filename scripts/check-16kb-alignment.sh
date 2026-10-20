#!/usr/bin/env bash
# Verifies an APK is 16 KB page-size compliant:
#  1) zip entries for .so files are 16 KB aligned (uncompressed), and
#  2) every ELF LOAD segment of every bundled .so is aligned to >= 2^14.
# Usage: scripts/check-16kb-alignment.sh path/to/app.apk
set -euo pipefail
APK="${1:?apk path}"
BT="${ANDROID_HOME:?ANDROID_HOME not set}/build-tools/$(ls "$ANDROID_HOME/build-tools" | sort -V | tail -1)"

"$BT/zipalign" -c -P 16 4 "$APK"
echo "zipalign: OK (16 KB)"

TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
unzip -q -o "$APK" 'lib/*' -d "$TMP" 2>/dev/null || { echo "No native libs: OK"; exit 0; }
fail=0
while IFS= read -r so; do
  for align in $(readelf -lW "$so" | awk '/LOAD/{print $NF}'); do
    if (( align < 0x4000 )); then echo "UNALIGNED ($align): ${so#$TMP/}"; fail=1; fi
  done
done < <(find "$TMP/lib" -name '*.so')
(( fail == 0 )) && echo "ELF LOAD segments: OK (>= 16 KB)" || exit 1
