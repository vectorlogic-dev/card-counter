package com.vectorlogic.blackjackcounter.desktop

import com.vectorlogic.blackjackcounter.domain.model.CardRank
import com.vectorlogic.blackjackcounter.presentation.counter.CounterShortcut
import java.awt.Container
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CounterKeyboardTest {
    private val source = Container()

    private fun key(
        code: Int,
        char: Char = KeyEvent.CHAR_UNDEFINED,
        modifiers: Int = 0,
        id: Int = KeyEvent.KEY_PRESSED,
        at: Long = 0L
    ) = KeyEvent(source, id, at, modifiers, code, char)

    private fun rankFor(event: KeyEvent): CardRank? = (shortcutFor(event) as? CounterShortcut.Card)?.rank

    @Test
    fun `digits enter their card from the top row and the number pad`() {
        val ranks = listOf(
            CardRank.TEN, null, CardRank.TWO, CardRank.THREE, CardRank.FOUR, CardRank.FIVE,
            CardRank.SIX, CardRank.SEVEN, CardRank.EIGHT, CardRank.NINE
        )
        ranks.forEachIndexed { digit, rank ->
            assertEquals(rank, rankFor(key(KeyEvent.VK_0 + digit, '0' + digit)), "top row $digit")
            assertEquals(rank, rankFor(key(KeyEvent.VK_NUMPAD0 + digit, '0' + digit)), "number pad $digit")
        }
    }

    @Test
    fun `letters enter aces and tens in either case`() {
        assertEquals(CardRank.ACE, rankFor(key(KeyEvent.VK_A, 'a')))
        assertEquals(CardRank.ACE, rankFor(key(KeyEvent.VK_A, 'A', InputEvent.SHIFT_DOWN_MASK)))
        listOf(KeyEvent.VK_T to 't', KeyEvent.VK_J to 'j', KeyEvent.VK_Q to 'q', KeyEvent.VK_K to 'k').forEach { (code, char) ->
            assertEquals(CardRank.TEN, rankFor(key(code, char)), "$char")
        }
    }

    @Test
    fun `digits typed with shift still count, and the symbols on digit keys do not`() {
        // On a French keyboard the top row needs Shift for digits.
        assertEquals(CardRank.EIGHT, rankFor(key(KeyEvent.VK_UNDERSCORE, '8', InputEvent.SHIFT_DOWN_MASK)))
        assertNull(shortcutFor(key(KeyEvent.VK_8, '*', InputEvent.SHIFT_DOWN_MASK)))
    }

    @Test
    fun `backspace, ctrl Z and cmd Z undo`() {
        assertEquals(CounterShortcut.Undo, shortcutFor(key(KeyEvent.VK_BACK_SPACE, '\b')))
        assertEquals(CounterShortcut.Undo, shortcutFor(key(KeyEvent.VK_Z, '\u001a', InputEvent.CTRL_DOWN_MASK)))
        assertEquals(CounterShortcut.Undo, shortcutFor(key(KeyEvent.VK_Z, 'z', InputEvent.META_DOWN_MASK)))
    }

    @Test
    fun `other keys and system shortcuts do nothing`() {
        assertNull(shortcutFor(key(KeyEvent.VK_Z, 'z')))
        assertNull(shortcutFor(key(KeyEvent.VK_ENTER, '\n')))
        listOf(InputEvent.CTRL_DOWN_MASK, InputEvent.META_DOWN_MASK, InputEvent.ALT_DOWN_MASK).forEach { modifier ->
            assertNull(shortcutFor(key(KeyEvent.VK_A, 'a', modifier)), "A with $modifier")
            assertNull(shortcutFor(key(KeyEvent.VK_5, '5', modifier)), "5 with $modifier")
        }
        assertNull(shortcutFor(key(KeyEvent.VK_Z, 'Z', InputEvent.META_DOWN_MASK or InputEvent.SHIFT_DOWN_MASK)))
    }

    /** What a [CounterKeyboard] sends for [events]. */
    private fun sentFor(events: CounterKeyboard.() -> Unit): List<CounterShortcut> {
        val sent = mutableListOf<CounterShortcut>()
        CounterKeyboard { sent.add(it) }.events()
        return sent
    }

    private val five = CounterShortcut.Card(CardRank.FIVE)

    private fun pressFive(at: Long) = key(KeyEvent.VK_5, '5', at = at)
    private fun releaseFive(at: Long) = key(KeyEvent.VK_5, '5', id = KeyEvent.KEY_RELEASED, at = at)

    @Test
    fun `holding a key enters one card on Windows and macOS`() {
        val sent = sentFor {
            listOf(0L, 500L, 530L, 560L).forEach { onKeyEvent(pressFive(it)) }
            onKeyEvent(releaseFive(580L))
        }
        assertEquals(listOf(five), sent)
    }

    @Test
    fun `holding a key enters one card on Linux, which pairs each repeat with a release`() {
        val sent = sentFor {
            onKeyEvent(pressFive(0L))
            listOf(500L, 530L, 560L).forEach {
                onKeyEvent(releaseFive(it))
                onKeyEvent(pressFive(it))
            }
            onKeyEvent(releaseFive(580L))
        }
        assertEquals(listOf(five), sent)
    }

    @Test
    fun `pressing the same key again enters another card`() {
        val sent = sentFor {
            onKeyEvent(pressFive(0L))
            onKeyEvent(releaseFive(60L))
            onKeyEvent(pressFive(110L))
            onKeyEvent(releaseFive(170L))
        }
        assertEquals(listOf(five, five), sent)
    }

    @Test
    fun `fast typing with overlapping keys keeps every card`() {
        val sent = sentFor {
            onKeyEvent(pressFive(0L))
            onKeyEvent(key(KeyEvent.VK_A, 'a', at = 40L))
            onKeyEvent(releaseFive(60L))
            onKeyEvent(key(KeyEvent.VK_A, 'a', id = KeyEvent.KEY_RELEASED, at = 90L))
        }
        assertEquals(listOf(five, CounterShortcut.Card(CardRank.ACE)), sent)
    }

    @Test
    fun `a key released in another window works on its next press`() {
        val sent = sentFor {
            onKeyEvent(pressFive(0L))
            releaseAll()
            onKeyEvent(pressFive(5_000L))
        }
        assertEquals(listOf(five, five), sent)
    }

    @Test
    fun `repeated cmd Z keeps undoing when macOS drops the Z release`() {
        val sent = sentFor {
            listOf(0L, 400L).forEach { start ->
                onKeyEvent(key(KeyEvent.VK_META, modifiers = InputEvent.META_DOWN_MASK, at = start))
                onKeyEvent(key(KeyEvent.VK_Z, 'z', InputEvent.META_DOWN_MASK, at = start + 50))
                onKeyEvent(key(KeyEvent.VK_META, id = KeyEvent.KEY_RELEASED, at = start + 150))
            }
        }
        assertEquals(listOf<CounterShortcut>(CounterShortcut.Undo, CounterShortcut.Undo), sent)
    }
}
