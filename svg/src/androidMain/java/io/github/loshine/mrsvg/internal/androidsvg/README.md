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
- `<filter>` added, with the `feGaussianBlur` and `feColorMatrix` primitives (`FilterEffects` and the
  filter sections of `SVGAndroidRenderer` and `SVGParserImpl`). Filters that need anything else are
  ignored, as they are upstream.
