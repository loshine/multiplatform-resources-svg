# Vendored AndroidSVG

Source of [AndroidSVG](https://github.com/BigBadaboom/androidsvg), Copyright 2013-2018 Paul LeBeau,
Cave Rock Software Ltd., licensed under the Apache License 2.0 (see [LICENSE](LICENSE)).

- Upstream commit: `fef8b61f38d6ae6e5efde446fbbd7b6e291518fb` (`master`, 2025-06-01)
- These classes are implementation details of this library, not public API.

## Changes from upstream

- Package renamed from `com.caverock.androidsvg` so it can coexist with the original artifact
  (for example through `coil-svg`).
- Converted to Kotlin with the Java to Kotlin converter of Android Studio, and then rewritten to use the
  features of the language. **The files can no longer be compared or merged with upstream**: port upstream
  fixes by hand. Apart from the changes listed here, the converted code is meant to behave like the Java
  code, including its errors for invalid documents. Comments that mention upstream mark behaviour that is
  only kept for that reason.
- Removed, because nothing in this library uses it:
  - `SVGImageView` and its resources, `SimpleAssetResolver`, `BuildConfig` and debug logging.
  - The functions of `SVG` that load from strings, resources and assets, that render to a `Picture`, and
    that render a view by its id. Use `RenderOptions.view()` for the latter.
  - The `SVGParser` interface and the base classes of `CSS` and `RenderOptions`, which had a single
    implementation each.
  - The code for Android versions before 7.0, such as `CanvasLegacy` and clipping without `Path.op()`.
- Parsing tolerates XML pull parsers without `FEATURE_PROCESS_DOCDECL`, such as the one in Android
  Studio Preview.
- `<filter>` added, with the same primitives as Skia's SVG module: all of SVG 1.1 except
  `feConvolveMatrix` and `feTile`. See `FilterElements`, `FilterEffects`, `LightingEffect`,
  `TurbulenceEffect` and the filter section of `SVGAndroidRenderer`. Filters that need anything else are
  ignored, as they are upstream. `feImage` only accepts images, and `stitchTiles` has no effect. Where
  Skia deviates from the specification, the specification is followed: `discrete` and `gamma` transfer
  functions, the colour space of `flood-color`, `lighting-color` and displacement maps, and results named
  `BackgroundImage…`.
- `Box.union()` no longer returns a box that is too small if the other box starts further to the left or
  the top. This affected the bounding boxes of groups.
- Layers for opacity, masks and filters no longer cut off content in documents with a very small
  `viewBox`.
