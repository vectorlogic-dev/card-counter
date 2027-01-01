package com.vectorlogic.blackjackcounter.domain.drill

import com.vectorlogic.blackjackcounter.data.counting.CountingSystem
import com.vectorlogic.blackjackcounter.data.counting.HiLoCountingSystem
import com.vectorlogic.blackjackcounter.data.counting.OmegaIICountingSystem
import com.vectorlogic.blackjackcounter.data.counting.WongHalvesSystem
import kotlin.math.floor
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrueCountDrillTest {

    private val systems: List<CountingSystem> = listOf(HiLoCountingSystem, OmegaIICountingSystem, WongHalvesSystem)

    private fun rounds(system: CountingSystem, estimate: DeckEstimate): List<TrueCountRound> =
        (0 until 40).map { seed -> TrueCountDrill.newRound(system, estimate, Random(seed)) }

    @Test
    fun `answers round down, including below zero`() {
        fun answer(runningCount: Double, decksLeft: Double) = TrueCountQuestion(runningCount, decksLeft).answer

        assertEquals(3, answer(6.0, 2.0))
        assertEquals(2, answer(7.0, 2.5)) // +2.8
        assertEquals(-2, answer(-4.0, 2.5)) // -1.6
        assertEquals(-1, answer(-1.0, 5.5)) // -0.2: still below the index-0 plays
        assertEquals(0, answer(1.0, 5.5))
        assertEquals(-3, answer(-6.0, 2.0))
    }

    @Test
    fun `a round has ten different questions with a count to divide`() {
        systems.forEach { system ->
            DeckEstimate.entries.forEach { estimate ->
                rounds(system, estimate).forEach { round ->
                    assertEquals(TrueCountDrill.QUESTIONS_PER_ROUND, round.questions.toSet().size)
                    assertTrue(round.questions.none { it.runningCount == 0.0 })
                }
            }
        }
    }

    @Test
    fun `decks left follow the chosen estimate and stay inside the shoe`() {
        fun decksSeen(estimate: DeckEstimate) =
            rounds(HiLoCountingSystem, estimate).flatMap { it.questions }.map { it.decksLeft }.toSortedSet().toList()

        assertEquals(listOf(1.0, 2.0, 3.0, 4.0, 5.0), decksSeen(DeckEstimate.WHOLE_DECKS))
        assertEquals((1..11).map { it * 0.5 }, decksSeen(DeckEstimate.HALF_DECKS))
    }

    @Test
    fun `counts are ones the shoe can reach`() {
        rounds(HiLoCountingSystem, DeckEstimate.HALF_DECKS).flatMap { it.questions }.forEach { question ->
            // A balanced shoe ends at zero, so the cards dealt and the cards left both bound the count.
            val fewestCards = minOf(6 - question.decksLeft, question.decksLeft) * 52
            assertTrue(kotlin.math.abs(question.runningCount) <= fewestCards, "$question")
        }
    }

    @Test
    fun `the one-decimal true count never changes the whole number`() {
        // Otherwise a player dividing exactly and the app's rounded display would disagree.
        systems.forEach { system ->
            rounds(system, DeckEstimate.HALF_DECKS).flatMap { it.questions }.forEach { question ->
                assertEquals(floor(question.runningCount / question.decksLeft).toInt(), question.answer, "$question")
            }
        }
    }

    @Test
    fun `a round moves through its questions and scores them`() {
        val questions = listOf(
            TrueCountQuestion(6.0, 2.0),
            TrueCountQuestion(-4.0, 2.5)
        )
        var round = TrueCountRound(questions)
        assertEquals(round, round.next(), "can't skip a question")

        round = round.answer(3, elapsedMs = 2_000)
        assertTrue(round.isAnswered)
        assertEquals(round, round.answer(5, elapsedMs = 1), "the first answer stands")

        round = round.next()
        assertFalse(round.isAnswered)
        assertTrue(round.isLastQuestion)

        round = round.answer(-1, elapsedMs = 4_000).next()
        assertTrue(round.isFinished)
        assertEquals(1, round.correctCount)
        assertEquals(listOf(TrueCountMiss(questions[1], answered = -1)), round.misses)
        assertEquals(3_000.0, round.averageMs, 0.001)
        assertEquals(round, round.answer(1, elapsedMs = 1).next(), "a finished round stays as it is")
    }
}
