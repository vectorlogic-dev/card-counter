package com.vectorlogic.blackjackcounter.presentation.counter

import com.vectorlogic.blackjackcounter.domain.model.CardRank

/** What a keyboard shortcut does on the counter. */
sealed interface CounterShortcut {
    data class Card(val rank: CardRank) : CounterShortcut
    data object Undo : CounterShortcut
}

/**
 * Carries keyboard shortcuts from the desktop window to the [CounterScreen] it is passed to. The
 * screen ignores them while a dialog, the menu or the Strategy Chart is open, so typing a drill
 * answer never adds cards to the shoe behind it.
 */
class CounterShortcuts {
    internal var receiver: ((CounterShortcut) -> Boolean)? = null

    /** Returns whether the counter took the shortcut. */
    fun send(shortcut: CounterShortcut): Boolean = receiver?.invoke(shortcut) ?: false
}
