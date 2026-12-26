/*
   Copyright 2013 Paul LeBeau, Cave Rock Software Ltd.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
*/
package io.github.loshine.mrsvg.internal.androidsvg.utils

import android.util.Log
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PathDefinition

internal fun parsePoints(value: String, tag: String): FloatArray {
    val scan = TextScanner(value)
    var points = FloatArray(8)
    var size = 0
    while (!scan.empty()) {
        val x = scan.nextFloat()
        if (x.isNaN()) {
            throw SVGParseException(
                "Invalid <$tag> points attribute. Non-coordinate content found in list.",
            )
        }
        val y = scan.possibleNextFloat()
        if (y.isNaN()) {
            throw SVGParseException(
                "Invalid <$tag> points attribute. There should be an even number of " +
                    "coordinates.",
            )
        }
        scan.skipCommaWhitespace()
        if (size == points.size) points = points.copyOf(size * 2)
        points[size++] = x
        points[size++] = y
    }
    return if (size == points.size) points else points.copyOf(size)
}

/**
 * Parse the string that defines a path. If there are any errors, the valid portion of the path up
 * until the first error is returned.
 */
internal fun parsePath(value: String): PathDefinition {
    val path = PathDefinition()
    val scan = TextScanner(value)
    var command = scan.nextLetter() ?: return path
    // Invalid path - doesn't start with a move
    if (command != 'M' && command != 'm') return path

    // The last point visited in the subpath
    var currentX = 0f
    var currentY = 0f
    // The initial point of current subpath
    var lastMoveX = 0f
    var lastMoveY = 0f
    // Last control point of the just completed bezier curve.
    var lastControlX = 0f
    var lastControlY = 0f

    fun badCoords(command: Char): PathDefinition {
        Log.e("SVGParser", "Bad path coords for $command path segment")
        return path
    }

    while (true) {
        scan.skipWhitespace()
        when (command) {
            'M',
            'm' -> {
                var x = scan.nextFloat()
                var y = scan.checkedNextFloat(x)
                if (y.isNaN()) return badCoords(command)
                // Relative moveto at the start of a path is treated as an absolute moveto.
                if (command == 'm' && !path.isEmpty) {
                    x += currentX
                    y += currentY
                }
                path.moveTo(x, y)
                currentX = x
                currentY = y
                lastMoveX = x
                lastMoveY = y
                lastControlX = x
                lastControlY = y
                // Any subsequent coord pairs should be treated as a lineto.
                command = if (command == 'm') 'l' else 'L'
            }
            'L',
            'l' -> {
                var x = scan.nextFloat()
                var y = scan.checkedNextFloat(x)
                if (y.isNaN()) return badCoords(command)
                if (command == 'l') {
                    x += currentX
                    y += currentY
                }
                path.lineTo(x, y)
                currentX = x
                currentY = y
                lastControlX = x
                lastControlY = y
            }
            'C',
            'c' -> {
                var x1 = scan.nextFloat()
                var y1 = scan.checkedNextFloat(x1)
                var x2 = scan.checkedNextFloat(y1)
                var y2 = scan.checkedNextFloat(x2)
                var x = scan.checkedNextFloat(y2)
                var y = scan.checkedNextFloat(x)
                if (y.isNaN()) return badCoords(command)
                if (command == 'c') {
                    x += currentX
                    y += currentY
                    x1 += currentX
                    y1 += currentY
                    x2 += currentX
                    y2 += currentY
                }
                path.cubicTo(x1, y1, x2, y2, x, y)
                lastControlX = x2
                lastControlY = y2
                currentX = x
                currentY = y
            }
            'S',
            's' -> {
                val x1 = 2 * currentX - lastControlX
                val y1 = 2 * currentY - lastControlY
                var x2 = scan.nextFloat()
                var y2 = scan.checkedNextFloat(x2)
                var x = scan.checkedNextFloat(y2)
                var y = scan.checkedNextFloat(x)
                if (y.isNaN()) return badCoords(command)
                if (command == 's') {
                    x += currentX
                    y += currentY
                    x2 += currentX
                    y2 += currentY
                }
                path.cubicTo(x1, y1, x2, y2, x, y)
                lastControlX = x2
                lastControlY = y2
                currentX = x
                currentY = y
            }
            'Z',
            'z' -> {
                path.close()
                currentX = lastMoveX
                currentY = lastMoveY
                lastControlX = lastMoveX
                lastControlY = lastMoveY
            }
            'H',
            'h' -> {
                var x = scan.nextFloat()
                if (x.isNaN()) return badCoords(command)
                if (command == 'h') x += currentX
                path.lineTo(x, currentY)
                currentX = x
                lastControlX = x
                lastControlY = currentY
            }
            'V',
            'v' -> {
                var y = scan.nextFloat()
                if (y.isNaN()) return badCoords(command)
                if (command == 'v') y += currentY
                path.lineTo(currentX, y)
                currentY = y
                lastControlX = currentX
                lastControlY = y
            }
            'Q',
            'q' -> {
                var x1 = scan.nextFloat()
                var y1 = scan.checkedNextFloat(x1)
                var x = scan.checkedNextFloat(y1)
                var y = scan.checkedNextFloat(x)
                if (y.isNaN()) return badCoords(command)
                if (command == 'q') {
                    x += currentX
                    y += currentY
                    x1 += currentX
                    y1 += currentY
                }
                path.quadTo(x1, y1, x, y)
                lastControlX = x1
                lastControlY = y1
                currentX = x
                currentY = y
            }
            'T',
            't' -> {
                val x1 = 2 * currentX - lastControlX
                val y1 = 2 * currentY - lastControlY
                var x = scan.nextFloat()
                var y = scan.checkedNextFloat(x)
                if (y.isNaN()) return badCoords(command)
                if (command == 't') {
                    x += currentX
                    y += currentY
                }
                path.quadTo(x1, y1, x, y)
                lastControlX = x1
                lastControlY = y1
                currentX = x
                currentY = y
            }
            'A',
            'a' -> {
                val rx = scan.nextFloat()
                val ry = scan.checkedNextFloat(rx)
                val xAxisRotation = scan.checkedNextFloat(ry)
                val largeArcFlag = scan.possibleNextFlag()
                val sweepFlag = scan.checkedNextFlag(largeArcFlag)
                var x = scan.checkedNextFloat(sweepFlag)
                var y = scan.checkedNextFloat(x)
                if (largeArcFlag == null || sweepFlag == null || y.isNaN() || rx < 0 || ry < 0) {
                    return badCoords(command)
                }
                if (command == 'a') {
                    x += currentX
                    y += currentY
                }
                path.arcTo(rx, ry, xAxisRotation, largeArcFlag, sweepFlag, x, y)
                currentX = x
                currentY = y
                lastControlX = x
                lastControlY = y
            }
            else -> return path
        }

        scan.skipCommaWhitespace()
        if (scan.empty()) return path

        val next = scan.nextLetter()
        if (next != null) {
            command = next
        } else if (command == 'Z' || command == 'z') {
            // Closepath takes no coordinates, so it cannot repeat implicitly.
            return path
        }
    }
}
