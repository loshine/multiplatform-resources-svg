package io.github.loshine.mrsvg

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.util.Log
import kotlin.concurrent.thread
import kotlin.system.exitProcess

private fun runBenchmark(context: Context, runner: BenchmarkRunner, native: Boolean) {
    val example = context.assets.open("example.svg").use { it.readBytes() }
    Thread.sleep(500)
    runner.emit("BENCH_START sdk=${Build.VERSION.SDK_INT} vm=${System.getProperty("java.vm.name")}")
    check(runner.allocated.asLong > 0)
    val cases = SvgBenchmarkCases(runner, batchScale = 3)
    cases.run(context, example, if (native) NativeHeapProbe(runner)::measure else null)
    runner.emit("BENCH_DONE")
}

/** apksim runs on HotSpot. Resolve management classes only in this entry point. */
public class BenchmarkActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        thread(name = "svg-worker") {
            try {
                val bean =
                    Class.forName("java.lang.management.ManagementFactory")
                        .getMethod("getThreadMXBean")
                        .invoke(null)
                val readBytes =
                    Class.forName("com.sun.management.ThreadMXBean")
                        .getMethod("getCurrentThreadAllocatedBytes")
                val runner =
                    BenchmarkRunner({ readBytes.invoke(bean) as Long }) { Log.i("Mrsvg", it) }
                runBenchmark(applicationContext, runner, native = false)
                exitProcess(0)
            } catch (e: Throwable) {
                Log.e("Mrsvg", "BENCH_ERROR", e)
                exitProcess(1)
            }
        }
    }
}

/** ART reports process-wide allocations. Return the log directly to adb. */
public class BenchmarkInstrumentation : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val log = StringBuilder()
        val runner =
            BenchmarkRunner(
                { checkNotNull(Debug.getRuntimeStat("art.gc.bytes-allocated")).toLong() },
                { log.appendLine(it) },
            )
        val status =
            try {
                runBenchmark(targetContext.applicationContext, runner, native = true)
                Activity.RESULT_OK
            } catch (e: Throwable) {
                log.appendLine("BENCH_ERROR ${e.stackTraceToString()}")
                Activity.RESULT_CANCELED
            }
        finish(status, Bundle().apply { putString(REPORT_KEY_STREAMRESULT, log.toString()) })
    }
}

private class NativeHeapProbe(private val runner: BenchmarkRunner) {
    @Volatile private var retained: List<SvgDocument>? = null

    fun measure(name: String, bytes: ByteArray) {
        val canvas =
            android.graphics.Canvas(
                android.graphics.Bitmap.createBitmap(
                    64,
                    64,
                    android.graphics.Bitmap.Config.ARGB_8888,
                ),
            )
        val documents = List(32) { AndroidSvgDecoder.decode(bytes) }
        retained = documents
        val before = sample()
        for (document in documents) {
            document.renderToCanvas(canvas, 64f, 64f)
            document.renderToCanvas(canvas, 48f, 48f)
        }
        val after = sample()
        runner.emit("NATIVE $name count=32 before=$before after=$after delta=${after - before}")
        retained = null
    }

    private fun sample(): Long {
        repeat(2) {
            Runtime.getRuntime().gc()
            System.runFinalization()
            Thread.sleep(60)
        }
        return Debug.getNativeHeapAllocatedSize()
    }
}
