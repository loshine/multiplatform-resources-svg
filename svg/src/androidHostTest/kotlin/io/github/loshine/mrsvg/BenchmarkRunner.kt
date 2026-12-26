package io.github.loshine.mrsvg

import java.util.Locale
import java.util.function.LongSupplier

/** One optional verification pass, four warmups, then the median of seven batches. */
internal class BenchmarkRunner(
    val allocated: LongSupplier,
    val emit: (String) -> Unit,
) {
    inline fun measure(
        name: String,
        count: Int,
        probe: Boolean = false,
        batch: Sample.(Boolean) -> Unit,
    ) {
        val nanos = LongArray(7)
        val bytes = LongArray(7)
        val sample = Sample(allocated)
        for (round in (if (probe) -5 else -4) until nanos.size) {
            sample.batch(round == -5)
            if (round >= 0) {
                nanos[round] = sample.nanos
                bytes[round] = sample.bytes
            }
        }
        nanos.sort()
        bytes.sort()
        emit(
            String.format(
                Locale.ROOT,
                "MRSVG %s %.1f B/op %.1f ns/op",
                name,
                bytes[bytes.size / 2].toDouble() / count,
                nanos[nanos.size / 2].toDouble() / count,
            ),
        )
    }

    // Painter hits start timing after composition and priming. First draws include both.
    class Sample(private val allocated: LongSupplier) {
        var nanos = 0L
            private set

        var bytes = 0L
            private set

        fun start() {
            bytes = allocated.asLong
            nanos = System.nanoTime()
        }

        fun stop() {
            nanos = System.nanoTime() - nanos
            bytes = allocated.asLong - bytes
        }
    }
}
