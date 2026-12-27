# Multiplatform Resources SVG

[![Maven Central](https://img.shields.io/maven-central/v/io.github.loshine/multiplatform-resources-svg?style=flat&logo=apachemaven&logoColor=white&label=Maven%20Central&color=2563EB)](https://central.sonatype.com/artifact/io.github.loshine/multiplatform-resources-svg)
[![CI on main](https://img.shields.io/github/actions/workflow/status/loshine/multiplatform-resources-svg/ci.yml?branch=main&style=flat&logo=githubactions&logoColor=white&label=CI%20%28main%29)](https://github.com/loshine/multiplatform-resources-svg/actions/workflows/ci.yml?query=branch%3Amain)
[![Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-475569?style=flat)](LICENSE)
[![Kotlin Multiplatform – Android, iOS, JVM, JS, Wasm](https://img.shields.io/badge/KMP-Android%20%C2%B7%20iOS%20%C2%B7%20JVM%20%C2%B7%20JS%20%C2%B7%20Wasm-7F52FF?style=flat&logo=kotlin&logoColor=white)](#supported-targets)

[中文](./README_CN.md)

Render SVG resources with one [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) API. [Compare Android and desktop Skia output](#rendering-comparison).

## Features

- **Android** uses [AndroidSVG](https://bigbadaboom.github.io/androidsvg/) with on-demand rasterization and a bounded LRU document cache.
- **Compose Preview** in Android Studio supports `SvgImage` and `rememberSvgPainter` directly in `@Preview` composables. No preview-specific loading code is needed. See the [gallery example](composeApp/src/commonMain/kotlin/io/github/loshine/svg/example/App.kt#L44).
- **iOS, JVM, JS and Wasm** use Compose Resources to select the SVG and a Skia painter to render it. Each painter caches its last rasterized image.
- **Unified API**: Exposes a simple `rememberSvgPainter` Composable that works across all supported targets.

## Installation

Add the dependency to your `build.gradle.kts` (commonMain):

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            // Replace with latest version
            implementation("io.github.loshine:multiplatform-resources-svg:{latest_version}")
        }
    }
}
```

## Usage

Use `rememberSvgPainter` to load and render your SVG resources. This function acts as a drop-in replacement for `painterResource` when working with SVGs, ensuring optimal handling on Android.

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import io.github.loshine.mrsvg.rememberSvgPainter
import kotlinproject.composeapp.generated.resources.Res
import kotlinproject.composeapp.generated.resources.my_icon

@Composable
fun MyIcon() {
    Image(
        painter = rememberSvgPainter(Res.drawable.my_icon),
        contentDescription = "My Icon"
    )
}
```

### SvgImage

Alternatively, you can use the `SvgImage` composable directly, which wraps `Image` and `rememberSvgPainter` for convenience:

```kotlin
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.loshine.mrsvg.SvgImage
import kotlinproject.composeapp.generated.resources.Res
import kotlinproject.composeapp.generated.resources.my_icon

@Composable
fun MyIcon() {
    SvgImage(
        resource = Res.drawable.my_icon,
        contentDescription = "My Icon",
        // Optional: Apply modifiers, scaling, etc.
        modifier = Modifier.size(24.dp)
    )
}
```

## SVG gallery

Run `./gradlew :composeApp:run` to open the desktop gallery. The Android and iOS samples load the [same SVG files](composeApp/src/commonMain/composeResources/drawable). Filter by category and open a card to see a larger rendering, the SVG elements involved, and the expected result. Cards marked **Platform differences** explain how AndroidSVG and desktop Skia differ.

Try **Viewport** to compare `meet`, `slice`, and `none` on the same face. When adding an SVG, register it in [Gallery.kt](composeApp/src/commonMain/kotlin/io/github/loshine/svg/example/Gallery.kt).

## Supported Targets

| Target | SVG renderer | Initial load |
| --- | --- | --- |
| Android | [Vendored AndroidSVG](svg/src/androidMain/kotlin/io/github/loshine/mrsvg/internal/androidsvg/README.md) | Asynchronous on a cache miss at runtime, synchronous in Android Studio Preview |
| iOS, JVM (Desktop) | Skia `SVGDOM` | Reads packaged resources synchronously |
| JS, Wasm (JS) | Skia `SVGDOM` | Loads asynchronously with a blank placeholder |

## Rendering comparison

Each pair shows **AndroidSVG on the left and desktop Skia on the right**. Both use the [same SVG files](composeApp/src/commonMain/composeResources/drawable). The smiley's proportions and the star's shadow look similar. Look at the cherries, the arrowhead and the lettering for more pronounced differences.

[![Eight pairs showing aspect ratio, CSS, markers, text, embedded images, symbols, displacement and shadows](docs/rendering/android-vs-desktop.png)](docs/rendering/android-vs-desktop-all.png)

**[View all 38 pairs at full resolution](docs/rendering/android-vs-desktop-all.png)** · 200 × 120 px per tile · Compose Resources 1.13.0 · Skiko 0.156.1

The Android images come from Robolectric (API 35, native graphics) and the desktop images from the JVM on macOS arm64. iOS, JS and Wasm share the Skia rendering code but were not captured here. The table describes these specific samples.

| SVG feature | AndroidSVG | Desktop Skia |
| --- | :---: | --- |
| `preserveAspectRatio` | ✅ | ✅ |
| Inline `style` | ✅ | ✅ |
| `use` referencing `path` | ✅ | ✅ |
| `mask` | ✅ | ⚠️ Top and bottom of the curve clipped |
| `feDisplacementMap` | ✅ | ⚠️ Different wave pattern |
| `feDiffuseLighting`, `feSpecularLighting` | ✅ | ⚠️ Paler highlights |
| Class and ID selectors in `<style>` | ✅ | ❌ Fill colors ignored |
| `solidColor` | ✅ | ❌ Gray fallback used |
| `use` referencing `symbol` | ✅ | ❌ Hearts missing |
| `marker` | ✅ | ❌ Dots and arrowhead missing |
| `switch` | ✅ | ❌ Fallback check mark missing |
| `text`, `tspan`, `textPath`, `tref` | ✅ | ❌ Text missing |
| Embedded PNG in `image` and `feImage` | ✅ | ❌ Embedded image missing |

**For consistent exports**, set key colors directly with `fill` and `stroke`. Convert lettering and arrowheads to paths when their appearance must stay fixed. See [reuse.svg](composeApp/src/commonMain/composeResources/drawable/reuse.svg) for path reuse. Android skips the entire filter if it contains `feConvolveMatrix`, `feDropShadow` or `feTile`. For shadows, see how [shadow.svg](composeApp/src/commonMain/composeResources/drawable/shadow.svg) combines blur, offset and merge operations.

## Notes & Limitations

- **Simple icons**: For simple monochrome or flat UI icons, prefer Android Vector Drawable (`.xml`) with Compose Multiplatform's built-in `painterResource`—it renders natively as Compose `ImageVector` across all platforms with zero extra runtime dependencies.
- **Aspect ratio.** Compose's `contentScale` determines the drawing bounds. Within those bounds, both renderers honor the SVG's `preserveAspectRatio` (default `xMidYMid meet`). Use `slice` to fill and crop, or `none` to stretch.
- **Bitmap limits.** Each painter limits its backing bitmap to 4096 px per side and 4,194,304 pixels (16 MiB for ARGB_8888). Larger images keep their logical viewport and render at reduced resolution. Multiple painters and reallocations can increase total memory usage.

## Acknowledgments

This library wouldn't be possible without the following amazing open-source project:

- [AndroidSVG](https://bigbadaboom.github.io/androidsvg/): A powerful SVG rendering library for Android. A modified copy of its source is [vendored](svg/src/androidMain/kotlin/io/github/loshine/mrsvg/internal/androidsvg/README.md) in this library under the Apache License 2.0.

## License

[Apache License 2.0](LICENSE)
