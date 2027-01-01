package com.vectorlogic.blackjackcounter.desktop

import com.vectorlogic.blackjackcounter.domain.model.CardRank
import com.vectorlogic.blackjackcounter.presentation.counter.CounterShortcut
import java.awt.event.KeyEvent

/**
 * Turns key presses in the window into counter shortcuts: A, 2 to 9, and 0, T, J, Q or K for the
 * 10-K button; Backspace, Ctrl+Z or Cmd+Z to undo. 1 does nothing, so typing "10" adds one card.
 *
 * @param send passes a shortcut on and returns whether it was taken.
 */
internal class CounterKeyboard(private val send: (CounterShortcut) -> Boolean) {
    private val heldKeys = mutableSetOf<Int>()
    private val releaseTimes = mutableMapOf<Int, Long>()

    /** Returns whether the press was used, so the window does nothing else with it. */
    fun onKeyEvent(event: KeyEvent): Boolean {
        when (event.id) {
            KeyEvent.KEY_PRESSED -> {
                val shortcut = shortcutFor(event) ?: return false
                // Holding a key must not keep adding cards, so only its first press counts.
                return if (isAutoRepeat(event)) true else send(shortcut)
            }
            KeyEvent.KEY_RELEASED -> {
                heldKeys -= event.keyCode
                releaseTimes[event.keyCode] = event.`when`
                // macOS can drop the release of a key that was held together with Cmd.
                if (event.keyCode == KeyEvent.VK_META) heldKeys.clear()
            }
        }
        return false
    }

    /** For when the window loses focus: releases that happen in another window never arrive. */
    fun releaseAll() {
        heldKeys.clear()
        releaseTimes.clear()
    }

    /**
     * Windows and macOS repeat a held key as presses only. Linux (X11) sends a release and a press
     * at the same moment for each repeat, closer together than a finger can manage.
     */
    private fun isAutoRepeat(event: KeyEvent): Boolean {
        val isHeld = !heldKeys.add(event.keyCode)
        val releasedAt = releaseTimes[event.keyCode]
        return isHeld || (releasedAt != null && event.`when` - releasedAt <= REPEAT_GAP_MS)
    }

    private companion object {
        const val REPEAT_GAP_MS = 5L
    }
}

internal fun shortcutFor(event: KeyEvent): CounterShortcut? {
    if (event.isAltDown || event.isAltGraphDown) return null
    if (event.isControlDown || event.isMetaDown) {
        return CounterShortcut.Undo.takeIf { event.keyCode == KeyEvent.VK_Z && !event.isShiftDown }
    }
    if (event.keyCode == KeyEvent.VK_BACK_SPACE) return CounterShortcut.Undo
    return cardFor(event)?.let(CounterShortcut::Card)
}

// Digits go by the character typed, which also covers the number pad and keyboards where digits
// need Shift. Letters go by key, so Caps Lock doesn't matter.
private fun cardFor(event: KeyEvent): CardRank? = when (event.keyChar) {
    '2' -> CardRank.TWO
    '3' -> CardRank.THREE
    '4' -> CardRank.FOUR
    '5' -> CardRank.FIVE
    '6' -> CardRank.SIX
    '7' -> CardRank.SEVEN
    '8' -> CardRank.EIGHT
    '9' -> CardRank.NINE
    '0' -> CardRank.TEN
    else -> when (event.keyCode) {
        KeyEvent.VK_A -> CardRank.ACE
        // The pad has one 10-K button, and every system gives these cards the same tag.
        KeyEvent.VK_T, KeyEvent.VK_J, KeyEvent.VK_Q, KeyEvent.VK_K -> CardRank.TEN
        else -> null
    }
}
