package com.vectorlogic.blackjackcounter.presentation.drill

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vectorlogic.blackjackcounter.domain.drill.TrueCountAnswer
import com.vectorlogic.blackjackcounter.domain.drill.TrueCountQuestion
import com.vectorlogic.blackjackcounter.domain.drill.TrueCountRound
import com.vectorlogic.blackjackcounter.presentation.counter.formatSignedCount
import com.vectorlogic.blackjackcounter.presentation.quiz.HandFact
import com.vectorlogic.blackjackcounter.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal val TrueCountRoundSaver: Saver<TrueCountRound, Any> = listSaver(
    save = { round ->
        listOf(
            round.position,
            round.questions.flatMap { listOf(it.runningCount, it.decksLeft) }.toDoubleArray(),
            round.answers.flatMap { listOf(it.value.toLong(), it.elapsedMs) }.toLongArray()
        )
    },
    restore = { (position, questions, answers) ->
        TrueCountRound(
            questions = (questions as DoubleArray).toList().chunked(2) { (count, decks) -> TrueCountQuestion(count, decks) },
            answers = (answers as LongArray).toList().chunked(2) { (value, ms) -> TrueCountAnswer(value.toInt(), ms) },
            position = position as Int
        )
    }
)

@Composable
internal fun TrueCountContent(
    round: TrueCountRound,
    userInput: String,
    onUserInputChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Column(
        modifier = Modifier
            .heightIn(max = 560.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (round.isFinished) {
            TrueCountResults(round)
        } else {
            TrueCountQuestionContent(round, userInput, onUserInputChanged, onSubmit)
        }
    }
}

@Composable
private fun TrueCountQuestionContent(
    round: TrueCountRound,
    userInput: String,
    onUserInputChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val question = round.questions[round.position]
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            stringResource(Res.string.quiz_progress, round.position + 1, round.questions.size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            pluralStringResource(Res.plurals.quiz_score_so_far, round.correctCount, round.correctCount),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
            HandFact(
                label = stringResource(Res.string.drill_running_count),
                value = formatSignedCount(question.runningCount),
                modifier = Modifier.weight(1f)
            )
            HandFact(
                label = stringResource(Res.string.drill_decks_left),
                value = formatCount(question.decksLeft),
                modifier = Modifier.weight(1f)
            )
        }
    }
    // Above the answer, where an open phone keyboard doesn't cover the feedback.
    if (round.isAnswered) {
        val isCorrect = round.answers[round.position].value == question.answer
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isCorrect) {
                    stringResource(Res.string.quiz_correct)
                } else {
                    stringResource(Res.string.drill_true_count_wrong, formatSignedCount(question.answer.toDouble()))
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Text(workingFor(question), style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        // Repeats both numbers: on a phone held sideways, the keyboard leaves room for little more
        // than this line and the answer.
        Text(
            stringResource(
                Res.string.drill_true_count_question,
                formatSignedCount(question.runningCount),
                formatCount(question.decksLeft)
            ),
            style = MaterialTheme.typography.bodyMedium
        )
    }
    CountField(
        userInput = userInput,
        onUserInputChanged = onUserInputChanged,
        onSubmit = onSubmit
    )
}

@Composable
private fun TrueCountResults(round: TrueCountRound) {
    val misses = round.misses
    Text(
        pluralStringResource(Res.plurals.quiz_result_score, round.correctCount, round.correctCount, round.answers.size),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = if (misses.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
    Text(
        stringResource(Res.string.drill_true_count_average, "%.1f".format(round.averageMs / 1000.0)),
        style = MaterialTheme.typography.bodyMedium
    )
    if (misses.isNotEmpty()) {
        Text(
            stringResource(Res.string.quiz_result_review),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        misses.forEach { miss ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(workingFor(miss.question), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(Res.string.drill_true_count_you_said, formatSignedCount(miss.answered.toDouble())),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** "-4 ÷ 2.5 = -1.6, rounded down to -2", or just the division when it comes out whole. */
@Composable
private fun workingFor(question: TrueCountQuestion): String {
    val count = formatSignedCount(question.runningCount)
    val decks = formatCount(question.decksLeft)
    val trueCount = formatSignedCount(question.trueCount)
    return if (question.trueCount == question.answer.toDouble()) {
        stringResource(Res.string.drill_true_count_working_exact, count, decks, trueCount)
    } else {
        stringResource(
            Res.string.drill_true_count_working,
            count, decks, trueCount, formatSignedCount(question.answer.toDouble())
        )
    }
}
