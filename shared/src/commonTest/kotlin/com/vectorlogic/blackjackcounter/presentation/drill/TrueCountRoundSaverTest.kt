package com.vectorlogic.blackjackcounter.presentation.drill

import androidx.compose.runtime.saveable.SaverScope
import com.vectorlogic.blackjackcounter.data.counting.WongHalvesSystem
import com.vectorlogic.blackjackcounter.domain.drill.DeckEstimate
import com.vectorlogic.blackjackcounter.domain.drill.TrueCountDrill
import com.vectorlogic.blackjackcounter.domain.drill.TrueCountRound
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A rotation must bring back the same round, mid-question or showing feedback. */
class TrueCountRoundSaverTest {

    private fun restored(round: TrueCountRound): TrueCountRound? {
        val saved = with(TrueCountRoundSaver) { SaverScope { true }.save(round) }
        return TrueCountRoundSaver.restore(assertNotNull(saved))
    }

    @Test
    fun `a round is restored as it was`() {
        val fresh = TrueCountDrill.newRound(WongHalvesSystem, DeckEstimate.HALF_DECKS, Random(1))
        val answered = fresh.answer(-3, elapsedMs = 2_500).next().answer(7, elapsedMs = 900)
        listOf(TrueCountRound(emptyList()), fresh, answered, answered.next()).forEach { round ->
            assertEquals(round, restored(round))
        }
    }
}
