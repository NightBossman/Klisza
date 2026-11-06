package pl.nightbosman.klisza

import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowThrottleTest {
    @Test fun firstChangeIsImmediateAndBurstEndsWithLatestValue() = runBlocking {
        val source = MutableStateFlow(0)
        val seen = mutableListOf<Pair<Int, Long>>()
        val started = System.nanoTime()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            source.throttleLatest(200).collect { seen += it to (System.nanoTime() - started) / 1_000_000 }
        }
        assertEquals(listOf(0), seen.map { it.first })
        for (value in 1..60) { source.value = value; delay(5) }
        delay(600)
        collector.cancel()
        assertEquals(60, seen.last().first)
        assertTrue("A burst must yield at most one update per period: $seen",
            seen.zipWithNext().all { (previous, next) -> next.second - previous.second >= 180 })
        assertTrue("60 writes must collapse into far fewer updates: $seen", seen.size < 20)
    }

    @Test fun isolatedChangeAfterQuietPeriodIsNotDelayed() = runBlocking {
        val source = MutableStateFlow(0)
        val seen = mutableListOf<Int>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { source.throttleLatest(100).collect { seen += it } }
        delay(250)
        source.value = 1
        delay(40)
        collector.cancel()
        assertEquals(listOf(0, 1), seen)
    }
}
