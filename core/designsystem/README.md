# core:designsystem

Chapter's tokens and shared components. Feature code reads everything through `ChapterTheme`
(`colors`, `typography`, `shapes`, `spacing`, `haptics`, `reducedMotion`). The values follow the
redesign spec (`design/chapter-redesign-spec.md`, Appendix 3).

## Colour rules

1. Accent *text and icons* use `accentText`, never `accent`. `accent` is for fills: the primary
   button, the played part of a progress bar, switch tracks, selected states.
   `scripts/check-accent-text.sh` (run in CI) flags `Text(color = …accent)` and `tint = …accent`.
2. At most one `accent`-filled element per screen at rest. Selected tabs count. Use
   `secondaryContainer` for every other emphasis.
3. `tertiary` (teal) means *state*, never *action*: finished, on server, downloaded.
4. `error` is for problems and destructive confirmations. "Missing" rows use `onSurfaceMuted`
   text with an `error` icon.
5. Never put `onSurfaceMuted` on `accentContainer` or `secondaryContainer`; use their `on*` roles.
6. Feature code never uses `Color(0x…)`, `.copy(alpha = …)` on brand colours, or `Color.White`
   (the Now Playing stage has its own tokens).

`ChapterColorsTest` measures every text/surface pair against every static palette (light, dark,
true black × standard, medium and high contrast). With wallpaper colours on, debug builds log any
pair under its threshold (`ChapterContrast` tag).

## Surfaces

`background` (L0) → `card` (L1) → `sheet` (L2) → `surfaceHighest` (L2+). Floating elements (mini
player, selection bar) use `Modifier.floatingElevation(shape)`: a soft shadow in light, a 1 dp
hairline in dark. High contrast adds a 1 dp `outline` border to card groups.

## Type

`InterText` (opsz 14) below 20 sp, `InterTitle` (opsz 24) for the 20 sp top bar, `InterDisplay`
(opsz 32) at 22 sp and up. Body styles get weight 450 in dark themes. Time styles use `tnum, ss01`.

## Progress

`ChapterProgressBar` (row, 4 dp), `ChapterMiniProgress` (3 dp), `ChapterCoverProgress` (on art),
`ChapterSegmentedProgress` (by chapter), `ChapterProgressRing`, `ChapterLoadingBar`. Round caps,
visible tracks; `finished = true` draws a full teal bar. Never animate progress on playback ticks.

## Motion and haptics

Springs (`ChapterMotion.spatialFast/Default/Slow/Expressive`, `effectsFast/Default/Slow`) for
anything positional or gesture-driven; tweens (`SHORT`/`MEDIUM`/`LONG`/`XLONG`) only for appear and
disappear. When `ChapterTheme.reducedMotion` is true: no infinite or decorative animation, springs
become snaps or 150 ms crossfades, the play button stays a circle.

Haptics go through `ChapterTheme.haptics` (`play`, `pause`, `skip`, `confirm`, `segmentTick`, …), so
`ChapterTheme(hapticsEnabled = false)` turns every one off. Haptics still fire with reduced motion.
