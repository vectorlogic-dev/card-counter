package com.vectorlogic.blackjackcounter.desktop

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.vectorlogic.blackjackcounter.domain.model.CardRank
import com.vectorlogic.blackjackcounter.presentation.counter.CounterScreen
import com.vectorlogic.blackjackcounter.presentation.counter.CounterShortcut
import com.vectorlogic.blackjackcounter.presentation.counter.CounterShortcuts
import com.vectorlogic.blackjackcounter.ui.theme.BlackjackCounterTheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Shortcuts reach the counter, and only while nothing is open over it. */
@OptIn(ExperimentalTestApi::class)
class CounterShortcutsTest {
    private val five = CounterShortcut.Card(CardRank.FIVE)

    private fun withCounter(block: ComposeUiTest.(CounterShortcuts) -> Unit) = runDesktopComposeUiTest(480, 900) {
        val shortcuts = CounterShortcuts()
        setContent { BlackjackCounterTheme { CounterScreen(shortcuts = shortcuts) } }
        waitForIdle()
        block(shortcuts)
    }

    private fun ComposeUiTest.openMenu(): List<String> {
        onNodeWithContentDescription("Menu").performClick()
        return onAllNodes(hasClickAction() and hasAnyAncestor(isPopup())).fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text } }
    }

    @Test
    fun `cards and undo change the count`() = withCounter { shortcuts ->
        onNodeWithText("Click, or type A, 2–9, 0").assertIsDisplayed()

        assertTrue(shortcuts.send(five))
        assertTrue(shortcuts.send(CounterShortcut.Card(CardRank.SIX)))
        waitForIdle()
        onNodeWithText("+2").assertIsDisplayed()

        assertTrue(shortcuts.send(CounterShortcut.Undo))
        assertTrue(shortcuts.send(CounterShortcut.Undo))
        waitForIdle()
        onNodeWithText("Click, or type A, 2–9, 0").assertIsDisplayed()
    }

    @Test
    fun `shortcuts wait while the menu or anything it opens is up`() {
        // Read from the menu itself, so a new entry is covered as soon as it is added.
        var entries = emptyList<String>()
        withCounter { shortcuts ->
            entries = openMenu()
            assertFalse(shortcuts.send(five), "menu")
        }
        assertTrue(entries.size >= 7, "menu entries: $entries")

        entries.forEach { entry ->
            withCounter { shortcuts ->
                // With a card in the shoe, Reset Count asks first like every other entry opens something.
                shortcuts.send(five)
                openMenu()
                onNodeWithText(entry).performClick()
                waitForIdle()
                assertFalse(shortcuts.send(five), entry)
            }
        }
    }

    @Test
    fun `shortcuts wait while help or the strategy chart is open`() {
        withCounter { shortcuts ->
            onNodeWithContentDescription("Help").performClick()
            waitForIdle()
            onNodeWithText("Keyboard").assertIsDisplayed()
            assertFalse(shortcuts.send(five))
            onNodeWithText("Close").performClick()
            waitForIdle()
            assertTrue(shortcuts.send(five))
        }
        withCounter { shortcuts ->
            onNodeWithText("Strategy Chart").performClick()
            waitForIdle()
            assertFalse(shortcuts.send(five))
        }
    }
}
