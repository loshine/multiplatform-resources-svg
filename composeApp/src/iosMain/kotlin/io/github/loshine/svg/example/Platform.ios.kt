package io.github.loshine.svg.example

import platform.UIKit.UIDevice

internal actual fun platformName(): String =
    with(UIDevice.currentDevice) { "${systemName()} $systemVersion · Skia" }
