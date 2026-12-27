# Multiplatform Resources SVG

[![Maven Central](https://img.shields.io/maven-central/v/io.github.loshine/multiplatform-resources-svg?style=flat&logo=apachemaven&logoColor=white&label=Maven%20Central&color=2563EB)](https://central.sonatype.com/artifact/io.github.loshine/multiplatform-resources-svg)
[![主分支 CI](https://img.shields.io/github/actions/workflow/status/loshine/multiplatform-resources-svg/ci.yml?branch=main&style=flat&logo=githubactions&logoColor=white&label=CI%20%28main%29)](https://github.com/loshine/multiplatform-resources-svg/actions/workflows/ci.yml?query=branch%3Amain)
[![Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-475569?style=flat)](LICENSE)
[![Kotlin Multiplatform – Android, iOS, JVM, JS, Wasm](https://img.shields.io/badge/KMP-Android%20%C2%B7%20iOS%20%C2%B7%20JVM%20%C2%B7%20JS%20%C2%B7%20Wasm-7F52FF?style=flat&logo=kotlin&logoColor=white)](#支持的平台)

[English](./README.md)

使用同一套 [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) API 加载和绘制 SVG 资源。查看 [Android 与桌面 Skia 的渲染对照](#跨平台渲染对照)。

## 特性

- **Android** 基于 [AndroidSVG](https://bigbadaboom.github.io/androidsvg/) 按需光栅化，内置有界 LRU 文档缓存。
- **Compose Preview** 支持在 Android Studio 的 `@Preview` 中直接使用 `SvgImage` 或 `rememberSvgPainter` 预览 SVG 资源，无需为预览单独编写加载逻辑。参见[画廊示例](composeApp/src/commonMain/kotlin/io/github/loshine/svg/example/App.kt#L44)。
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

| 平台 | SVG 渲染器 | 首次加载 |
| --- | --- | --- |
| Android | [内置的 AndroidSVG](svg/src/androidMain/kotlin/io/github/loshine/mrsvg/internal/androidsvg/README.md) | 运行时未命中缓存时异步加载，Android Studio Preview 中同步加载 |
| iOS、JVM（桌面） | Skia `SVGDOM` | 同步读取打包资源 |
| JS、Wasm (JS) | Skia `SVGDOM` | 异步加载，等待期间显示空白占位 |

## 跨平台渲染对照

每组**左侧为 AndroidSVG，右侧为桌面 Skia**。两端使用[同一组 SVG 源文件](composeApp/src/commonMain/composeResources/drawable)。笑脸的宽高比和星星的阴影在两端接近，樱桃的颜色、折线的箭头和文字则有明显差异。

[![8 组渲染对照，包括宽高比、CSS、标记、文字、嵌入图片、符号、位移和阴影](docs/rendering/android-vs-desktop.png)](docs/rendering/android-vs-desktop-all.png)

**[查看全部 38 组渲染对照原图](docs/rendering/android-vs-desktop-all.png)** · 每格 200 × 120 px · Compose Resources 1.13.0 · Skiko 0.156.1

Android 图像由 Robolectric（API 35，原生图形模式）生成，桌面图像来自 macOS arm64 上的 JVM。iOS、JS 和 Wasm 共用 Skia 渲染代码，本次未在这些平台采集图像。下表只描述本次示例的实际表现。

| SVG 特性 | AndroidSVG | 桌面 Skia |
| --- | :---: | --- |
| `preserveAspectRatio` | ✅ | ✅ |
| 内联 `style` | ✅ | ✅ |
| `use` 引用 `path` | ✅ | ✅ |
| `mask` | ✅ | ⚠️ 曲线上下边缘被裁切 |
| `feDisplacementMap` | ✅ | ⚠️ 波形不同 |
| `feDiffuseLighting`、`feSpecularLighting` | ✅ | ⚠️ 高光颜色偏浅 |
| `<style>` 中的类和 ID 选择器 | ✅ | ❌ 未应用填充色 |
| `solidColor` | ✅ | ❌ 显示灰色后备色 |
| `use` 引用 `symbol` | ✅ | ❌ 心形缺失 |
| `marker` | ✅ | ❌ 圆点和箭头缺失 |
| `switch` | ✅ | ❌ 未显示备用分支的对勾 |
| `text`、`tspan`、`textPath`、`tref` | ✅ | ❌ 文字缺失 |
| `image`、`feImage` 内嵌 PNG | ✅ | ❌ 未显示内嵌图片 |

**跨平台导出时**，建议将关键颜色直接写入 `fill` 和 `stroke`，把需要固定外观的文字和箭头转为路径。复用图形可参考 [reuse.svg](composeApp/src/commonMain/composeResources/drawable/reuse.svg)。Android 遇到 `feConvolveMatrix`、`feDropShadow` 或 `feTile` 时会跳过整个滤镜。需要阴影时可参考 [shadow.svg](composeApp/src/commonMain/composeResources/drawable/shadow.svg) 组合模糊、偏移和合并效果。

## 使用说明与限制

- **简单图标建议**：对于简单的单色或扁平 UI 图标，建议优先转为 Android Vector Drawable（`.xml`）并直接使用 Compose Multiplatform 内置的 `painterResource`，可在全平台原生以 `ImageVector` 渲染且零额外依赖。
- **宽高比**由两层设置控制。Compose 的 `contentScale` 决定绘制区域，两个渲染器都按 SVG 的 `preserveAspectRatio` 将 `viewBox` 映射到该区域。默认的 `xMidYMid meet` 会等比居中完整展示，`slice` 会等比铺满并裁切，`none` 会拉伸填满。
- **位图上限**为每个 Painter 单边 4096 px、总计 4,194,304 像素（ARGB_8888 约 16 MiB）。超出时保持逻辑绘制区域并降低光栅化分辨率。多个 Painter 和位图重分配仍会增加内存占用。

## 致谢

感谢以下优秀的开源项目，为本库提供了核心支持：

- [AndroidSVG](https://bigbadaboom.github.io/androidsvg/): 为 Android 平台提供了强大的 SVG 渲染能力。本库按 Apache License 2.0 [内置了其源码的修改版](svg/src/androidMain/kotlin/io/github/loshine/mrsvg/internal/androidsvg/README.md)。

## 许可证

[Apache License 2.0](LICENSE)
