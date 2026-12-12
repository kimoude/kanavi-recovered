package app.kanavi.recovered

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class LearningTest {
    @Test fun shuffleKeepsTheDeckAndAvoidsImmediateRepeat() {
        val cards = (1..10).map(Int::toString)
        val first = newRound(cards, null, Random(1))
        val second = newRound(cards, first.cards, Random(1))
        assertEquals(cards.toSet(), second.cards.toSet())
        assertNotEquals(first.cards, second.cards)
        assertNull(generateSequence(second) { it.advance() }.elementAt(10).current)
    }

    @Test fun acceptsLocalizedAliasesButRejectsEmptyAndUnmatchedAnswers() {
        assertTrue(accepts(" ＢＡＫＥＲＹ！ ", listOf("Bakery")))
        assertTrue(accepts("薬局", listOf("薬局")))
        assertFalse(accepts("???", listOf("Bakery")))
        assertFalse(accepts("Bakery near me", listOf("Bakery")))
    }
}
