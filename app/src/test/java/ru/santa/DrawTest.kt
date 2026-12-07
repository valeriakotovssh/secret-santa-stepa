package ru.santa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.random.Random

class DrawTest {
    private fun people(n: Int) = List(n) { Participant("P$it", "+7900000000$it") }

    @Test
    fun everyoneGivesAndReceivesExactlyOnce() {
        repeat(200) { seed ->
            val p = people(3 + seed % 8)
            val pairs = Draw.cycle(p, Random(seed))
            assertEquals(p.toSet(), pairs.map { it.first }.toSet())
            assertEquals(p.toSet(), pairs.map { it.second }.toSet())
            pairs.forEach { assertNotEquals(it.first, it.second) }
        }
    }

    @Test
    fun formsSingleCycle() {
        val p = people(7)
        val map = Draw.cycle(p, Random(42)).toMap()
        var cur = p[0]
        val seen = mutableSetOf<Participant>()
        repeat(p.size) { seen += cur; cur = map.getValue(cur) }
        assertEquals(p.size, seen.size)
        assertEquals(p[0], cur)
    }

    @Test
    fun phoneNormalization() {
        assertEquals("+79001234567", Phones.normalize("+7 (900) 123-45-67"))
        assertEquals("89001234567", Phones.normalize("8 900 123 45 67"))
    }
}
