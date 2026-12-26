package io.github.loshine.mrsvg.internal.androidsvg.utils

// Only copied when benchmarking revisions from before the value parser was extracted.
internal fun parseLength(value: String): SVGBase.Length = SVGParserImpl.parseLength(value)
