package io.github.loshine.mrsvg

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale
import java.util.function.LongSupplier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.ResourceItem

/** Runtime resource loading and software Compose drawing, without a display refresh delay. */
@OptIn(InternalResourceApi::class)
internal class PainterBenchmark(private val context: Context, private val allocated: LongSupplier) {
    private val resource =
        DrawableResource(
            "drawable:icon",
            setOf(
                ResourceItem(
                    emptySet(),
                    "composeResources/test_module_a/drawable/icon.svg",
                    -1,
                    -1,
                ),
            ),
        )
    private val density = Density(1f)
    private val scope = CanvasDrawScope()

    private class Frame(
        val width: Int = 64,
        val height: Int = width,
        val alpha: Float = 1f,
        val filter: ColorFilter? = null,
    ) {
        val size = Size(width.toFloat(), height.toFloat())
    }

    fun run() = runBlocking {
        val clock =
            object : MonotonicFrameClock {
                override suspend fun <R> withFrameNanos(onFrame: (Long) -> R) =
                    onFrame(System.nanoTime())
            }
        val recomposer = Recomposer(coroutineContext + clock)
        val job = launch(clock) { recomposer.runRecomposeAndApplyChanges() }
        // A standalone composition has no Android owner to deliver snapshot changes.
        val writes = Channel<Unit>(Channel.CONFLATED)
        val observer = Snapshot.registerGlobalWriteObserver { writes.trySend(Unit) }
        val notifier = launch { for (signal in writes) Snapshot.sendApplyNotifications() }
        val normal = Frame()
        val blue = ColorFilter.tint(Color.Blue)
        fun alternating(other: Frame, count: Int) =
            List(count) { if (it % 2 == 0) other else normal }
        try {
            benchmark(recomposer, "cold", listOf(normal), cold = true, first = true)
            benchmark(recomposer, "warm", listOf(normal), first = true)
            benchmark(recomposer, "hit", List(100) { normal })
            benchmark(recomposer, "alpha", alternating(Frame(alpha = 0.5f), 100))
            benchmark(recomposer, "tint", alternating(Frame(filter = blue), 100))
            benchmark(recomposer, "grow", (100..200).map { Frame(it) })
            benchmark(recomposer, "alternate", alternating(Frame(128), 20))
            benchmark(recomposer, "shrink", alternating(Frame(320), 10))
            benchmark(recomposer, "capped", alternating(Frame(4100, 32), 6))
        } finally {
            observer.dispose()
            notifier.cancel()
            recomposer.cancel()
            job.cancel()
            svgDocumentCache.clear()
        }
    }

    private suspend fun benchmark(
        recomposer: Recomposer,
        name: String,
        frames: List<Frame>,
        cold: Boolean = false,
        first: Boolean = false,
    ) {
        val target = ImageBitmap(frames.maxOf { it.width }, frames.maxOf { it.height })
        val output = target.asAndroidBitmap()
        val canvas = Canvas(target)
        val bytes = LongArray(7)
        val nanos = LongArray(7)
        // Run one instrumented sequence separately, then warm up and time clean sequences.
        for (round in -5 until nanos.size) {
            if (cold) svgDocumentCache.clear()
            val composition = Composition(NoOpApplier, recomposer)
            val ready = CompletableDeferred<AndroidSvgPainter>()
            var placeholder = false
            try {
                val probe = if (round == -5) BitmapStats() else null
                var before = allocated.asLong
                var start = System.nanoTime()
                composition.setContent {
                    CompositionLocalProvider(
                        LocalContext provides context,
                        LocalConfiguration provides context.resources.configuration,
                        LocalDensity provides density,
                    ) {
                        val painter = rememberSvgPainter(resource)
                        SideEffect {
                            if (painter is AndroidSvgPainter) ready.complete(painter)
                            else placeholder = true
                        }
                    }
                }
                val painter =
                    if (ready.isCompleted) ready.await() else withTimeout(5000L) { ready.await() }
                if (!first) {
                    draw(painter, canvas, Frame())
                    probe?.prime(painter)
                    before = allocated.asLong
                    start = System.nanoTime()
                }
                for (index in frames.indices) {
                    val frame = frames[index]
                    if (probe != null) output.eraseColor(0)
                    draw(painter, canvas, frame)
                    probe?.record(painter, output, frame)
                }
                val elapsed = System.nanoTime() - start
                val allocatedBytes = allocated.asLong - before
                check(placeholder == cold) { "Unexpected resource cache state for $name" }
                probe?.report(name, frames.size, output)
                if (round >= 0) {
                    nanos[round] = elapsed
                    bytes[round] = allocatedBytes
                }
            } finally {
                composition.dispose()
            }
        }
        nanos.sort()
        bytes.sort()
        println(
            String.format(
                Locale.ROOT,
                "MRSVG painter-%s %.1f B/op %.1f ns/op",
                name,
                bytes[3].toDouble() / frames.size,
                nanos[3].toDouble() / frames.size,
            ),
        )
    }

    private fun draw(painter: AndroidSvgPainter, canvas: Canvas, frame: Frame) {
        scope.draw(density, LayoutDirection.Ltr, canvas, frame.size) {
            with(painter) { draw(frame.size, frame.alpha, frame.filter) }
        }
    }

    /**
     * newBytes sums cache allocations over one sequence, excluding the priming draw. maxBytes and
     * endBytes describe the backing bitmap, not the logical draw size. swapBytes includes both
     * buffers during a replacement, not GC-delayed frees, GPU memory or the separate output bitmap.
     * A new bitmap or changed generation indicates a cache write, even without a new allocation.
     */
    private class BitmapStats {
        private var previous: Bitmap? = null
        private var generation = 0
        private var allocations = 0
        private var rasterizations = 0
        private var allocated = 0L
        private var largest = 0
        private var overlap = 0L

        fun prime(painter: AndroidSvgPainter) {
            val bitmap = checkNotNull(painter.drawCache.cachedImage).asAndroidBitmap()
            previous = bitmap
            generation = bitmap.generationId
            largest = bitmap.allocationByteCount
            overlap = largest.toLong()
        }

        fun record(painter: AndroidSvgPainter, output: Bitmap, frame: Frame) {
            val bitmap = checkNotNull(painter.drawCache.cachedImage).asAndroidBitmap()
            val size = bitmap.allocationByteCount
            check(size > 0 && size >= bitmap.byteCount)
            if (bitmap !== previous) {
                allocations++
                allocated += size
                overlap = maxOf(overlap, size.toLong() + (previous?.allocationByteCount ?: 0))
            }
            if (bitmap !== previous || generation != bitmap.generationId) rasterizations++
            largest = maxOf(largest, size)
            previous = bitmap
            generation = bitmap.generationId
            val pixel = output.getPixel(frame.width / 2, frame.height / 2)
            val alpha = android.graphics.Color.alpha(pixel)
            check(if (frame.alpha == 1f) alpha == 255 else alpha in 127..128)
            check((pixel and 0xffffff) == if (frame.filter == null) 0xff0000 else 0x0000ff)
        }

        fun report(name: String, count: Int, output: Bitmap) {
            println(
                "BITMAP painter-$name frames=$count raster=$rasterizations allocations=$allocations " +
                    "newBytes=$allocated maxBytes=$largest endBytes=${previous!!.allocationByteCount} " +
                    "swapBytes=$overlap targetBytes=${output.allocationByteCount}",
            )
        }
    }

    private object NoOpApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit

        override fun insertBottomUp(index: Int, instance: Unit) = Unit

        override fun remove(index: Int, count: Int) = Unit

        override fun move(from: Int, to: Int, count: Int) = Unit

        override fun onClear() = Unit
    }
}
