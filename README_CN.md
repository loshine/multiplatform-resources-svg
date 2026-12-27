# Multiplatform Resources SVG

[![Maven Central](https://img.shields.io/maven-central/v/io.github.loshine/multiplatform-resources-svg.svg)](https://central.sonatype.com/artifact/io.github.loshine/multiplatform-resources-svg)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](http://www.apache.org/licenses/LICENSE-2.0)
[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-blueviolet?logo=kotlin)](https://kotlinlang.org/docs/multiplatform.html)

[English](./README.md)

一个 Kotlin Multiplatform 库，为 SVG 资源渲染提供统一的 API，并针对特定平台进行了优化。

## 特性

- **Android** 基于 [AndroidSVG](https://bigbadaboom.github.io/androidsvg/) 按需光栅化，内置有界 LRU 文档缓存并支持 Android Studio Preview。
- **iOS、JVM、JS 和 Wasm** 通过 Compose Resources 选择 SVG 资源，使用 Skia 绘制。每个 Painter 都会缓存上次绘制的位图。
- **统一 API**: 提供简单的 `rememberSvgPainter` Composable 函数，适用于所有支持的目标平台。

## 安装

将依赖项添加到您的 `build.gradle.kts` (commonMain) 中：

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            // 请替换为最新版本
            implementation("io.github.loshine:multiplatform-resources-svg:{latest_version}")
        }
    }
}
```

## 使用方法

使用 `rememberSvgPainter` 来加载和渲染您的 SVG 资源。在处理 SVG 时，此函数可作为 `painterResource` 的直接替代品，确保在 Android 平台上获得最佳处理效果。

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
        contentDescription = "我的图标"
    )
}
```

### SvgImage

或者，您可以直接使用 `SvgImage` composable，它封装了 `Image` 和 `rememberSvgPainter`，更加方便：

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
        contentDescription = "我的图标",
        // 可选：应用修饰符、缩放等
        modifier = Modifier.size(24.dp)
    )
}
```

## SVG 示例画廊

运行 `./gradlew :composeApp:run` 打开桌面画廊。Android 和 iOS 示例也使用[同一组 SVG](composeApp/src/commonMain/composeResources/drawable)。选择分类后，点击卡片可放大查看图形、相关元素和预期效果。标有 `Platform differences` 的卡片会说明 AndroidSVG 与桌面 Skia 的渲染差异。

在 `Viewport` 分类中，可以用同一张笑脸比较 `meet`、`slice` 和 `none` 的效果。新增 SVG 时，请同时在 [Gallery.kt](composeApp/src/commonMain/kotlin/io/github/loshine/svg/example/Gallery.kt) 中登记示例。

## 支持的平台

- **Android**
- **iOS**
- **JVM (Desktop)**
- **JS**
- **Wasm (JS)**

## 使用说明与限制

- **简单图标建议**：对于简单的单色或扁平 UI 图标，建议优先转为 Android Vector Drawable（`.xml`）并直接使用 Compose Multiplatform 内置的 `painterResource`，可在全平台原生以 `ImageVector` 渲染且零额外依赖。
- **宽高比**由两层设置控制。Compose 的 `contentScale` 决定绘制区域，两个渲染器都按 SVG 的 `preserveAspectRatio` 将 `viewBox` 映射到该区域。默认的 `xMidYMid meet` 会等比居中完整展示，`slice` 会等比铺满并裁切，`none` 会拉伸填满。
- **渲染差异**仍可能出现在 CSS、文字、嵌入图片和滤镜上。Android 使用内置的 AndroidSVG，遇到包含 `feConvolveMatrix`、`feDropShadow` 或 `feTile` 的滤镜时会忽略整个滤镜。其他平台使用 Skia 的 `SVGDOM`。
- **位图上限**为每个 Painter 单边 4096 px、总计 4,194,304 像素（ARGB_8888 约 16 MiB）。超出时保持逻辑绘制区域并降低光栅化分辨率。多个 Painter 和位图重分配仍会增加内存占用。

## 致谢

感谢以下优秀的开源项目，为本库提供了核心支持：

- [AndroidSVG](https://bigbadaboom.github.io/androidsvg/): 为 Android 平台提供了强大的 SVG 渲染能力。本库按 Apache License 2.0 [内置了其源码的修改版](svg/src/androidMain/kotlin/io/github/loshine/mrsvg/internal/androidsvg/README.md)。

## 许可证

[Apache License 2.0](LICENSE)
