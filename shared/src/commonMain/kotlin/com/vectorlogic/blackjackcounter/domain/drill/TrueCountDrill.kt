package com.vectorlogic.blackjackcounter.domain.drill

import com.vectorlogic.blackjackcounter.data.counting.CountingSystem
import com.vectorlogic.blackjackcounter.domain.model.CounterCalculations
import kotlin.math.floor
import kotlin.random.Random

/** How finely the decks left are given, as a player would estimate them from the discard tray. */
enum class DeckEstimate(val step: Double) {
    WHOLE_DECKS(1.0),
    HALF_DECKS(0.5)
}

data class TrueCountQuestion(val runningCount: Double, val decksLeft: Double) {
    /** The true count to one decimal, as the counter shows it. */
    val trueCount: Double get() = CounterCalculations.decisionTrueCount(runningCount / decksLeft)

    /**
     * The whole number to answer with: rounded down, so -0.5 is -1. A whole-number index applies
     * in the app exactly when this has reached it (see CounterCalculations.decisionTrueCount);
     * cutting -0.5 to 0 would make the index-0 plays too early.
     */
    val answer: Int get() = floor(trueCount).toInt()
}

data class TrueCountAnswer(val value: Int, val elapsedMs: Long)

data class TrueCountMiss(val question: TrueCountQuestion, val answered: Int)

/** A round of conversions. [position] is the question on screen; once answered, it shows feedback. */
data class TrueCountRound(
    val questions: List<TrueCountQuestion>,
    val answers: List<TrueCountAnswer> = emptyList(),
    val position: Int = 0
) {
    val isFinished: Boolean get() = position >= questions.size
    val isAnswered: Boolean get() = !isFinished && answers.size > position
    val isLastQuestion: Boolean get() = position == questions.lastIndex

    val misses: List<TrueCountMiss>
        get() = questions.zip(answers)
            .filter { (question, answer) -> question.answer != answer.value }
            .map { (question, answer) -> TrueCountMiss(question, answer.value) }
    val correctCount: Int get() = answers.size - misses.size
    val averageMs: Double get() = if (answers.isEmpty()) 0.0 else answers.map { it.elapsedMs }.average()

    /** Ignored when the question already has an answer, so a double tap can't answer the next one. */
    fun answer(value: Int, elapsedMs: Long): TrueCountRound =
        if (isFinished || isAnswered) this else copy(answers = answers + TrueCountAnswer(value, elapsedMs))

    fun next(): TrueCountRound = if (isAnswered) copy(position = position + 1) else this
}

object TrueCountDrill {
    const val QUESTIONS_PER_ROUND = 10
    private const val SHOE_DECKS = 6
    private const val CARDS_PER_DECK = 52

    /**
     * Each question deals a shuffled six-deck shoe down to the decks left and takes the running
     * count there, so the counts are ones a real shoe reaches. Needs a system with a true count.
     */
    fun newRound(
        system: CountingSystem,
        estimate: DeckEstimate,
        random: Random = Random.Default
    ): TrueCountRound {
        // From one step into the shoe to one step from its end.
        val steps = (SHOE_DECKS / estimate.step).toInt() - 1
        val questions = generateSequence {
            val decksLeft = random.nextInt(1, steps + 1) * estimate.step
            val dealt = ((SHOE_DECKS - decksLeft) * CARDS_PER_DECK).toInt()
            val cards = DrillEngine.buildShoe(SHOE_DECKS).shuffled(random).take(dealt)
            TrueCountQuestion(DrillEngine.runningCountFor(system, cards), decksLeft)
        }
            // Zero divided by anything is no practice.
            .filter { it.runningCount != 0.0 }
            .distinct()
            .take(QUESTIONS_PER_ROUND)
            .toList()
        return TrueCountRound(questions)
    }
}
