package io.github.loshine.mrsvg

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BenchmarkRunnerTest {
    @Test
    fun excludesProbeAndWarmupsAndReportsMedianPerOperation() {
        var bytes = 0L
        val output = mutableListOf<String>()
        val runner = BenchmarkRunner({ bytes }) { output.add(it) }
        val allocations = listOf(100, 100, 100, 100, 100, 14, 2, 6, 4, 10, 12, 8)
        var index = 0
        runner.measure("test", count = 2, probe = true) { verify ->
            assertEquals(index == 0, verify)
            start()
            bytes += allocations[index++]
            stop()
            bytes += 100
        }
        assertEquals(allocations.size, index)
        assertTrue(output.single().startsWith("MRSVG test 4.0 B/op "))
    }
}
