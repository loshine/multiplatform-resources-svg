package io.github.loshine.svg.example

import android.os.Build

internal actual fun platformName(): String = "Android ${Build.VERSION.SDK_INT} · AndroidSVG"
