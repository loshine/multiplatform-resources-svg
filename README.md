# Multiplatform Resources SVG

[![Maven Central](https://img.shields.io/maven-central/v/io.github.loshine/multiplatform-resources-svg.svg)](https://central.sonatype.com/artifact/io.github.loshine/multiplatform-resources-svg)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](http://www.apache.org/licenses/LICENSE-2.0)
[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-blueviolet?logo=kotlin)](https://kotlinlang.org/docs/multiplatform.html)

[中文](./README_CN.md)

A Kotlin Multiplatform library that provides a unified API for rendering SVG resources, with platform-specific optimizations.

## Features

- **Android** uses [AndroidSVG](https://bigbadaboom.github.io/androidsvg/) with on-demand rasterization, a bounded LRU document cache and Android Studio Preview support.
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

- **Android**
- **iOS**
- **JVM (Desktop)**
- **JS**
- **Wasm (JS)**

## Notes & Limitations

- **Simple icons**: For simple monochrome or flat UI icons, prefer Android Vector Drawable (`.xml`) with Compose Multiplatform's built-in `painterResource`—it renders natively as Compose `ImageVector` across all platforms with zero extra runtime dependencies.
- **Aspect ratio.** Compose's `contentScale` determines the drawing bounds. Within those bounds, both renderers honor the SVG's `preserveAspectRatio` (default `xMidYMid meet`). Use `slice` to fill and crop, or `none` to stretch.
- **Renderer differences.** Android uses a vendored AndroidSVG implementation. It skips an entire filter if it contains `feConvolveMatrix`, `feDropShadow` or `feTile`. Other targets use Skia's `SVGDOM`. CSS, text, embedded images and filter effects may differ between engines.
- **Bitmap limits.** Each painter limits its backing bitmap to 4096 px per side and 4,194,304 pixels (16 MiB for ARGB_8888). Larger images keep their logical viewport and render at reduced resolution. Multiple painters and reallocations can increase total memory usage.

## Acknowledgments

This library wouldn't be possible without the following amazing open-source project:

- [AndroidSVG](https://bigbadaboom.github.io/androidsvg/): A powerful SVG rendering library for Android. A modified copy of its source is [vendored](svg/src/androidMain/kotlin/io/github/loshine/mrsvg/internal/androidsvg/README.md) in this library under the Apache License 2.0.

## License

[Apache License 2.0](LICENSE)
