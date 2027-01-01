package com.vectorlogic.blackjackcounter.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.vectorlogic.blackjackcounter.data.counting.CountingSystem
import com.vectorlogic.blackjackcounter.data.counting.HiLoCountingSystem
import com.vectorlogic.blackjackcounter.data.counting.KOCountingSystem
import com.vectorlogic.blackjackcounter.presentation.drill.DrillDialog
import com.vectorlogic.blackjackcounter.ui.theme.BlackjackCounterTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/** Plays the true count drill through its dialog. Saves renders next to CounterWindowSmokeTest's. */
@OptIn(ExperimentalTestApi::class)
class TrueCountDrillDialogTest {
    private var recordedDrills = 0

    private fun withDialog(
        system: CountingSystem,
        width: Int = 480,
        height: Int = 900,
        block: ComposeUiTest.() -> Unit
    ) = runDesktopComposeUiTest(width, height) {
        setContent {
            BlackjackCounterTheme {
                DrillDialog(system = system, onDrillFinished = { _, _ -> recordedDrills++ }, onDismiss = {})
            }
        }
        waitForIdle()
        block()
    }

    private fun ComposeUiTest.answerField(): SemanticsNodeInteraction = onNode(hasSetTextAction())

    private fun ComposeUiTest.save(name: String) {
        val dir = File("build/reports/desktop-screens").apply { mkdirs() }
        ImageIO.write(onNode(isDialog()).captureToImage().toAwtImage(), "png", File(dir, "$name.png"))
    }

    private fun checkRound(name: String, width: Int, height: Int) = withDialog(HiLoCountingSystem, width, height) {
        onNodeWithText("True count").performClick()
        save("$name-setup")
        onNodeWithText("Start").performClick()

        // 99 is always wrong; Done both submits and moves on, and a second answer changes nothing.
        answerField().performTextInput("99")
        answerField().performImeAction()
        onNode(hasText("The true count is", substring = true)).assertIsDisplayed()
        onNodeWithText("Next").assertIsDisplayed()
        save("$name-feedback")
        answerField().performTextInput("5")
        answerField().performImeAction()
        onNodeWithText("Question 2 of 10").assertIsDisplayed()
        onNodeWithText("Submit").assertIsNotEnabled()

        repeat(9) { i ->
            answerField().performTextInput("99")
            onNodeWithText("Submit").performClick()
            onNodeWithText(if (i == 8) "See results" else "Next").performClick()
        }
        onNodeWithText("0 of 10 correct").assertIsDisplayed()
        save("$name-results")
        onNodeWithText("Run again").performClick()
        onNodeWithText("Half decks").assertIsDisplayed()
        // True count rounds aren't kept in Practice Stats, so they mustn't count as running count drills.
        assertEquals(0, recordedDrills)
    }

    @Test
    fun `a round plays through at the default window size`() = checkRound("true-count-default", 480, 900)

    @Test
    fun `a round plays through at the minimum window size`() = checkRound("true-count-minimum", 360, 640)

    @Test
    fun `systems without a true count only offer the running count`() = withDialog(KOCountingSystem) {
        onNodeWithText("True count").assertIsNotEnabled()
        onNode(hasText("KO plays by its running count", substring = true)).assertIsDisplayed()
        save("true-count-ko")
    }
}
