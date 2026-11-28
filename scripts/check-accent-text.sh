#!/usr/bin/env bash
# Design-system rule (redesign spec, Appendix 3 §3.9): accent *text and icons* use
# `ChapterTheme.colors.accentText`, never `accent`. `accent` is for fills (buttons, tracks,
# switches, selected states), where it does not need to reach 4.5:1 against every surface.
#
# Flags single-line `Text(... color = ...colors.accent ...)`, `tint = ...colors.accent` and
# `focusedLabelColor = ...colors.accent`. A deliberate exception can end the line with
# `// accent-text-ok`.
set -euo pipefail
cd "$(dirname "$0")/.."

pattern='(Text\(.*color = [^,)]*colors\.accent\b|tint = [^,)]*colors\.accent\b|focusedLabelColor = [^,)]*colors\.accent\b)'
hits=$(grep -rnE --include='*.kt' "$pattern" app feature widget core | grep -v '/build/' | grep -v 'accent-text-ok' || true)

if [[ -n "$hits" ]]; then
  echo "Accent used as a text/icon colour. Use ChapterTheme.colors.accentText instead:"
  echo "$hits"
  exit 1
fi
echo "Accent text check passed."
