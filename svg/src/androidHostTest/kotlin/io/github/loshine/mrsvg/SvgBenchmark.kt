package io.github.loshine.mrsvg

import com.sun.management.ThreadMXBean
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.test.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Run with `./gradlew :svg:testAndroidHostTest --rerun -PsvgBenchmark`. Compare medians on the same
 * host and JDK. B/op covers only the calling JVM thread. Painter cases also report bitmap
 * allocation sizes separately, outside the timed batches. Timings are diagnostic and have no pass
 * threshold.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SvgBenchmark {
    @Test
    fun allocationsAndTime() {
        val bean = ManagementFactory.getThreadMXBean() as ThreadMXBean
        check(bean.isThreadAllocatedMemoryEnabled)
        val runner = BenchmarkRunner({ bean.currentThreadAllocatedBytes }, ::println)
        val example =
            File("../composeApp/src/commonMain/composeResources/drawable/compose-multiplatform.svg")
                .readBytes()
        SvgBenchmarkCases(runner).run(RuntimeEnvironment.getApplication(), example)
    }
}
