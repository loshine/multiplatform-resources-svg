# Vendored AndroidSVG

Source of [AndroidSVG](https://github.com/BigBadaboom/androidsvg), Copyright 2013-2018 Paul LeBeau,
Cave Rock Software Ltd., licensed under the Apache License 2.0 (see [LICENSE](LICENSE)).

- Upstream commit: `fef8b61f38d6ae6e5efde446fbbd7b6e291518fb` (`master`, 2025-06-01)
- These classes are implementation details of this library, not public API.

## Changes from upstream

- Package renamed from `com.caverock.androidsvg` so it can coexist with the original artifact
  (for example through `coil-svg`).
- `SVGImageView` and its resources removed.
- `BuildConfig` replaced with a constant, as the Kotlin Multiplatform Android plugin generates none.
- Parsing tolerates XML pull parsers without `FEATURE_PROCESS_DOCDECL`, such as the one in Android
  Studio Preview.
- `<filter>` added, with the same primitives as Skia's SVG module: all of SVG 1.1 except
  `feConvolveMatrix` and `feTile`. See `FilterElements`, `FilterEffects`, `LightingEffect`,
  `TurbulenceEffect` and the filter section of `SVGAndroidRenderer`. Filters that need anything else are
  ignored, as they are upstream. `feImage` only accepts images, and `stitchTiles` has no effect. Where Skia deviates from the specification, the specification is
  followed: `discrete` and `gamma` transfer functions, the colour space of `flood-color`,
  `lighting-color` and displacement maps, and results named `BackgroundImage…`.
- `Box.union()` no longer returns a box that is too small if the other box starts further to the left or
  the top. This affected the bounding boxes of groups.
- Layers for opacity, masks and filters no longer cut off content in documents with a very small
  `viewBox`.
